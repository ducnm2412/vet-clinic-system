package com.vetclinic.profile.security;

import com.vetclinic.profile.security.jwt.JwtAuthFilter;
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
                        // Danh sách bác sĩ công khai cho trang đặt lịch, không cần đăng nhập
                        .requestMatchers(HttpMethod.GET, "/profile/doctors").permitAll()
                        // Ảnh bác sĩ và nhân viên công khai; ảnh khách hàng chỉ cần đăng nhập
                        .requestMatchers(HttpMethod.GET, "/profile/photos/doctors/*", "/profile/photos/staff/*")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/profile/photos/**").authenticated()
                        // Staff hoặc Admin tra cứu hồ sơ một khách cụ thể
                        .requestMatchers(HttpMethod.GET, "/profile/customer/by-id/**", "/profile/customer/by-user/**").hasAnyRole("STAFF", "ADMIN")
                        // Admin tra tóm tắt hồ sơ nhiều khách một lượt
                        .requestMatchers(HttpMethod.GET, "/profile/customers/summary").hasRole("ADMIN")
                        .requestMatchers("/profile/customer/**").hasRole("CUSTOMER")
                        .requestMatchers("/profile/doctor/**").hasRole("DOCTOR")
                        // Chỉ Admin xem danh sách nhân viên, đặt trước rule chung của /profile/staff
                        .requestMatchers(HttpMethod.GET, "/profile/staff").hasRole("ADMIN")
                        .requestMatchers("/profile/staff/**").hasAnyRole("STAFF", "ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) ->
                        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Unauthorized")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
