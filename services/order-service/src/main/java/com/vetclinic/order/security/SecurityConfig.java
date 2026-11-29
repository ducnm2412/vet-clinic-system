package com.vetclinic.order.security;

import com.vetclinic.order.security.jwt.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()

                        // Cổng thanh toán gọi về không có token, kết quả được kiểm chữ ký sau
                        .requestMatchers(HttpMethod.POST, "/orders/pay/callback").permitAll()
                        .requestMatchers(HttpMethod.GET, "/orders/pay/vnpay/ipn", "/orders/pay/vnpay/return").permitAll()

                        // Số liệu thống kê chỉ dành cho quản trị viên
                        .requestMatchers("/orders/stats").hasRole("ADMIN")

                        // Khu xử lý đơn của nhân viên, phải khai trước /orders/**
                        // Ghi nhận hoàn tiền chỉ dành cho quản trị viên
                        .requestMatchers(HttpMethod.POST, "/orders/manage/*/refunded", "/orders/manage/*/refund/retry")
                        .hasRole("ADMIN")
                        .requestMatchers("/orders/manage/**").hasAnyRole("STAFF", "ADMIN")

                        // Giỏ hàng và đơn của chính khách
                        .requestMatchers("/cart/**").hasRole("CUSTOMER")
                        .requestMatchers("/orders/**").hasAnyRole("CUSTOMER", "STAFF", "ADMIN")

                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) ->
                        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Unauthorized")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
