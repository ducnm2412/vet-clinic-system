package com.vetclinic.product.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vetclinic.product.support.TestJwtSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        // Tắt listener RabbitMQ vì test này không cần broker
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
@Transactional
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private String tokenFor(String role) {
        return TestJwtSupport.token(jwtSecret, UUID.randomUUID(), List.of(role));
    }

    // Tạo một danh mục và trả về id
    private String createCategory(String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Thuc an\",\"slug\":\"" + slug + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();

        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    // Ẩn thay vì xoá

    @Test
    void hidingKeepsTheProductOutOfTheShopButStaffStillSeeIt() throws Exception {
        String categoryId = createCategory("thuc-an-hide");
        MvcResult created = mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":\"" + categoryId + "\",\"sku\":\"SKU-HIDE\",\"name\":\"Hat an kieng\","
                                + "\"price\":120000,\"unit\":\"goi\",\"initialStock\":5}"))
                .andExpect(status().isCreated())
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(put("/products/" + id + "/hide")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Khách không thấy nhưng nhân viên vẫn thấy hàng đã ẩn
        mockMvc.perform(get("/products/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/products/" + id).header("Authorization", "Bearer " + tokenFor("STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(5));

        mockMvc.perform(put("/products/" + id + "/unhide")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/products/" + id)).andExpect(status().isOk());
    }

    @Test
    void thereIsNoWayToDeleteAProductAnyMore() throws Exception {
        // Không còn endpoint xoá sản phẩm
        mockMvc.perform(delete("/products/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + tokenFor("ADMIN")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void onlyAdminHidesProducts() throws Exception {
        for (String role : List.of("STAFF", "DOCTOR", "CUSTOMER")) {
            mockMvc.perform(put("/products/" + UUID.randomUUID() + "/hide")
                            .header("Authorization", "Bearer " + tokenFor(role)))
                    .andExpect(status().isForbidden());
        }
    }

    // Tra cứu công khai

    @Test
    void search_withoutToken_isPublic() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void listCategories_withoutToken_isPublic() throws Exception {
        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk());
    }

    @Test
    void search_withAllFilters_runsWithoutTypeError() throws Exception {
        // Dùng đủ bốn bộ lọc để bắt lỗi suy kiểu tham số
        mockMvc.perform(get("/products")
                        .param("keyword", "hat")
                        .param("categoryId", UUID.randomUUID().toString())
                        .param("minPrice", "1000")
                        .param("maxPrice", "500000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void search_byKeyword_filtersResult() throws Exception {
        String categoryId = createCategory("thuc-an-search");

        mockMvc.perform(post("/products")
                .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoryId":"%s","sku":"SKU-SEARCH","name":"Pate ca ngu","price":25000,"unit":"lon"}
                        """.formatted(categoryId)));

        mockMvc.perform(get("/products").param("keyword", "pate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.sku == 'SKU-SEARCH')]").exists());

        mockMvc.perform(get("/products").param("keyword", "khong-ton-tai-xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // Hàng đã ẩn không lộ ra qua tìm kiếm công khai

    // Tạo một sản phẩm đã ẩn và trả về SKU
    private String createHiddenProduct(String slug, String sku) throws Exception {
        String categoryId = createCategory(slug);
        mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"%s","name":"Hang da an","price":10000,"unit":"cai","active":false}
                                """.formatted(categoryId, sku)))
                .andExpect(status().isCreated());
        return sku;
    }

    @Test
    void search_anonymousWithActiveOnlyFalse_stillHidesInactive() throws Exception {
        // Khách vãng lai không thấy hàng ẩn dù gửi activeOnly=false
        String sku = createHiddenProduct("vd01-anon", "SKU-VD01-ANON");

        mockMvc.perform(get("/products").param("activeOnly", "false").param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.sku == '%s')]".formatted(sku)).doesNotExist());
    }

    @Test
    void search_customerWithActiveOnlyFalse_stillHidesInactive() throws Exception {
        // Khách hàng đã đăng nhập cũng không thấy hàng ẩn
        String sku = createHiddenProduct("vd01-customer", "SKU-VD01-CUS");

        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + tokenFor("CUSTOMER"))
                        .param("activeOnly", "false").param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.sku == '%s')]".formatted(sku)).doesNotExist());
    }

    @Test
    void search_staffAndAdminWithActiveOnlyFalse_seeInactive() throws Exception {
        // Nhân viên và quản trị vẫn thấy hàng ẩn
        String sku = createHiddenProduct("vd01-staff", "SKU-VD01-STAFF");

        for (String role : List.of("STAFF", "ADMIN")) {
            mockMvc.perform(get("/products")
                            .header("Authorization", "Bearer " + tokenFor(role))
                            .param("activeOnly", "false").param("size", "200"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[?(@.sku == '%s')]".formatted(sku)).exists());
        }
    }

    @Test
    void search_staffWithoutActiveOnlyFalse_keepsDefaultOfActiveOnly() throws Exception {
        // Không xin xem hàng ẩn thì giữ bộ lọc mặc định
        String sku = createHiddenProduct("vd01-default", "SKU-VD01-DEF");

        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + tokenFor("STAFF"))
                        .param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.sku == '%s')]".formatted(sku)).doesNotExist());
    }

    // Hàng đã ẩn không tra được theo id

    // Tạo hàng ẩn và trả về id
    private String createHiddenProductId(String slug, String sku) throws Exception {
        String categoryId = createCategory(slug);
        String body = mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"%s","name":"Hang da an","price":10000,"unit":"cai","active":false}
                                """.formatted(categoryId, sku)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    @Test
    void getById_hiddenProduct_isNotFoundForOutsiders() throws Exception {
        // Người ngoài tra theo id hàng ẩn nhận 404
        String id = createHiddenProductId("vd24-outsider", "SKU-VD24-OUT");

        mockMvc.perform(get("/products/{id}", id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/products/{id}", id).header("Authorization", "Bearer " + tokenFor("CUSTOMER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/products/{id}", id).header("Authorization", "Bearer " + tokenFor("DOCTOR")))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_hiddenProduct_stillVisibleToStockKeepers() throws Exception {
        String id = createHiddenProductId("vd24-staff", "SKU-VD24-STAFF");

        for (String role : List.of("STAFF", "ADMIN")) {
            mockMvc.perform(get("/products/{id}", id).header("Authorization", "Bearer " + tokenFor(role)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.active").value(false));
        }
    }

    @Test
    void getById_productOnSale_staysPublic() throws Exception {
        String categoryId = createCategory("vd24-public");
        String body = mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-VD24-PUB","name":"Hang dang ban","price":10000,"unit":"cai"}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(get("/products/{id}", objectMapper.readTree(body).get("id").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SKU-VD24-PUB"));
    }

    // Quản trị danh mục và sản phẩm

    @Test
    void createCategory_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Thuc an\",\"slug\":\"thuc-an\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createCategory_withCustomerToken_returns403() throws Exception {
        mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + tokenFor("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Thuc an\",\"slug\":\"thuc-an-2\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createProduct_withAdminToken_succeeds() throws Exception {
        String categoryId = createCategory("thuc-an-3");

        mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-T1","name":"Hat cho cho",
                                 "price":150000,"unit":"goi","initialStock":10,"lowStockThreshold":3}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-T1"))
                .andExpect(jsonPath("$.stockQuantity").value(10))
                .andExpect(jsonPath("$.lowStock").value(false));
    }

    @Test
    void createProduct_responseIncludesTimestamps() throws Exception {
        // Response tạo sản phẩm phải có thời gian tạo và cập nhật
        String categoryId = createCategory("thuc-an-ts");

        mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-TS","name":"Hat","price":1000,"unit":"goi"}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createCategory_responseIncludesTimestamps() throws Exception {
        mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phu kien\",\"slug\":\"phu-kien-ts\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void createProduct_duplicateSku_returns409() throws Exception {
        String categoryId = createCategory("thuc-an-4");
        String body = """
                {"categoryId":"%s","sku":"SKU-DUP","name":"Hat","price":1000,"unit":"goi"}
                """.formatted(categoryId);

        mockMvc.perform(post("/products").header("Authorization", "Bearer " + tokenFor("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());

        mockMvc.perform(post("/products").header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void createProduct_unknownCategory_returns404() throws Exception {
        mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-T2","name":"Hat","price":1000,"unit":"goi"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void createProduct_withStaffToken_returns403() throws Exception {
        // STAFF không được tạo sản phẩm mới
        mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-T3","name":"Hat","price":1000,"unit":"goi"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isForbidden());
    }

    // Tồn kho

    @Test
    void lowStock_withCustomerToken_returns403() throws Exception {
        mockMvc.perform(get("/products/low-stock")
                        .header("Authorization", "Bearer " + tokenFor("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void lowStock_withStaffToken_returns200() throws Exception {
        mockMvc.perform(get("/products/low-stock")
                        .header("Authorization", "Bearer " + tokenFor("STAFF")))
                .andExpect(status().isOk());
    }

    @Test
    void adjustStock_withStaffToken_updatesQuantity() throws Exception {
        String categoryId = createCategory("thuc-an-5");

        MvcResult created = mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-T4","name":"Hat","price":1000,
                                 "unit":"goi","initialStock":5,"lowStockThreshold":2}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andReturn();

        String productId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(post("/products/" + productId + "/stock")
                        .header("Authorization", "Bearer " + tokenFor("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"IMPORT\",\"quantityChange\":7,\"note\":\"Nhap kho\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(12));

        // Lịch sử có hai dòng: tồn khởi tạo và lần nhập
        mockMvc.perform(get("/products/" + productId + "/stock-movements")
                        .header("Authorization", "Bearer " + tokenFor("STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void adjustStock_beyondAvailable_returns409() throws Exception {
        String categoryId = createCategory("thuc-an-6");

        MvcResult created = mockMvc.perform(post("/products")
                        .header("Authorization", "Bearer " + tokenFor("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","sku":"SKU-T5","name":"Hat","price":1000,
                                 "unit":"goi","initialStock":2}
                                """.formatted(categoryId)))
                .andReturn();

        String productId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(post("/products/" + productId + "/stock")
                        .header("Authorization", "Bearer " + tokenFor("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ADJUSTMENT\",\"quantityChange\":-10}"))
                .andExpect(status().isConflict());
    }
}
