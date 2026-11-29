package com.vetclinic.order.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Kiểm tra phân quyền qua toàn bộ chuỗi filter theo từng vai trò
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "order.mock-gateway.enabled=false"
})
@AutoConfigureMockMvc
class ManageEndpointsSecurityTest {

    @Autowired private MockMvc mvc;
    @Value("${jwt.secret}") private String jwtSecret;

    private String token(String role) {
        return "Bearer " + Jwts.builder()
                .subject(role.toLowerCase() + "@test.local")
                .claim("userId", UUID.randomUUID().toString())
                .claim("roles", List.of(role))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private int send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse().getStatus();
    }

    @Test
    void counterInvoice_rejectsAnonymousAndCustomer() throws Exception {
        assertThat(send(post("/orders/manage/counter").content("{}"))).isEqualTo(401);
        assertThat(send(post("/orders/manage/counter").content("{}").header("Authorization", token("CUSTOMER"))))
                .isEqualTo(403);
    }

    @Test
    void counterInvoice_letsStaffAndAdminThroughToValidation() throws Exception {
        assertThat(send(post("/orders/manage/counter").content("{}").header("Authorization", token("STAFF"))))
                .isEqualTo(400);
        assertThat(send(post("/orders/manage/counter").content("{}").header("Authorization", token("ADMIN"))))
                .isEqualTo(400);
    }

    @Test
    void counterInvoice_rejectsATokenSignedWithAnotherKey() throws Exception {
        String forged = "Bearer " + Jwts.builder()
                .claim("userId", UUID.randomUUID().toString())
                .claim("roles", List.of("ADMIN"))
                .signWith(Keys.hmacShaKeyFor("mot-khoa-khac-hoan-toan-32-ky-tu-tro-len".getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(send(post("/orders/manage/counter").content("{}").header("Authorization", forged))).isEqualTo(401);
    }

    @Test
    void examInvoice_rejectsAnonymousAndCustomer() throws Exception {
        String path = "/orders/manage/exam-invoice/" + UUID.randomUUID();
        assertThat(send(post(path))).isEqualTo(401);
        assertThat(send(post(path).header("Authorization", token("CUSTOMER")))).isEqualTo(403);
    }

    @Test
    void orderProcessingSteps_areStaffOnly() throws Exception {
        String id = UUID.randomUUID().toString();
        for (String step : List.of("confirm", "ship", "complete")) {
            assertThat(send(post("/orders/manage/" + id + "/" + step).header("Authorization", token("CUSTOMER"))))
                    .as(step).isEqualTo(403);
        }
        assertThat(send(post("/orders/manage/" + id + "/cancel").content("{}")
                .header("Authorization", token("CUSTOMER")))).isEqualTo(403);
        assertThat(send(put("/orders/manage/" + id + "/items").content("{\"items\":[]}")
                .header("Authorization", token("CUSTOMER")))).isEqualTo(403);
        assertThat(send(post("/orders/manage/" + id + "/collect").content("{}")
                .header("Authorization", token("CUSTOMER")))).isEqualTo(403);
    }

    @Test
    void startingAnOnlinePayment_needsLogin() throws Exception {
        assertThat(send(post("/orders/" + UUID.randomUUID() + "/pay"))).isEqualTo(401);
        assertThat(send(post("/orders/pay/mock/submit").content("{}"))).isEqualTo(401);
    }

    @Test
    void gatewayCallback_isReachableWithoutLogin() throws Exception {
        // Callback cổng không có token nhưng không được bị chặn 401 hoặc 403
        int status = send(post("/orders/pay/callback").content("{\"txnRef\":\"x\"}"));

        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void vnpayCallbacks_areReachableWithoutLoginButDoNothingWhenVnpayIsOff() throws Exception {
        // IPN và trang trả về của VNPAY không cần token
        mvc.perform(get("/orders/pay/vnpay/ipn")).andExpect(status().isOk());
        assertThat(mvc.perform(get("/orders/pay/vnpay/ipn")).andReturn().getResponse().getContentAsString())
                .contains("\"RspCode\":\"99\"");
        assertThat(mvc.perform(get("/orders/pay/vnpay/return")).andReturn().getResponse().getStatus()).isEqualTo(503);
    }
}
