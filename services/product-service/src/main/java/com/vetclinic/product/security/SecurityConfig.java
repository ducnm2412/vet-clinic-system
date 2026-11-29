package com.vetclinic.product.security;

import com.vetclinic.product.security.jwt.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
// Cấu hình bảo mật, thuốc và đơn mẫu phân quyền ở controller
@EnableMethodSecurity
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

                        // Tồn kho chỉ cho STAFF và ADMIN, phải khai trước rule công khai
                        .requestMatchers(HttpMethod.GET, "/products/low-stock").hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/products/*/stock-movements").hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/products/*/stock").hasAnyRole("STAFF", "ADMIN")
                        // Trừ kho theo đơn, order-service gọi bằng token nhân viên
                        .requestMatchers(HttpMethod.POST, "/products/stock/deduct").hasAnyRole("STAFF", "ADMIN")

                        // Tra cứu sản phẩm và danh mục công khai
                        .requestMatchers(HttpMethod.GET, "/products", "/products/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/categories", "/categories/*").permitAll()

                        // Quản trị danh mục và sản phẩm chỉ cho ADMIN
                        .requestMatchers("/categories/**").hasRole("ADMIN")
                        .requestMatchers("/products/**").hasRole("ADMIN")

                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) ->
                        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Unauthorized")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
