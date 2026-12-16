package com.smart.sport.config;

import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.security.JwtAuthFilter;
import com.smart.sport.security.JwtService;
import com.smart.sport.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwt, UserRepository users, JsonMapper json) {
        return http
                .csrf(AbstractHttpConfigurer::disable) // API dung Bearer token, khong dung cookie
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/health", "/error", "/socket.io/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/*").permitAll()
                        .requestMatchers("/api/admin/orders/**", "/api/admin/returns/**", "/api/chat/conversations")
                                .hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers("/api/admin/**", "/api/products/admin/**", "/api/products/embed-status")
                                .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories", "/api/coupons/public",
                                "/api/reviews/product/**", "/api/chat/admin-id",
                                "/api/flash-sales",
                                "/api/payment/vnpay-callback", "/api/payment/vnpay-ipn").permitAll()
                        .requestMatchers("/api/coupons/apply/*", "/api/coupons/available").authenticated()
                        .requestMatchers("/api/products/**", "/api/categories/**", "/api/coupons/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) -> {
                            Object error = request.getAttribute(JwtAuthFilter.ERROR_ATTRIBUTE);
                            writeError(json, response, 401, error == null ? "Chưa đăng nhập" : error.toString());
                        })
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(json, response, 403, "Không có quyền truy cập")))
                .addFilterBefore(new JwtAuthFilter(jwt, users), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /** Tat user mac dinh ma Spring Boot tu tao. */
    @Bean
    AuthenticationManager authenticationManager() {
        return authentication -> {
            throw new UnsupportedOperationException("Dang nhap duoc xu ly boi AuthService");
        };
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors-origins}") String origins) {
        List<String> allowed = Arrays.stream(origins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        CorsConfiguration config = new CorsConfiguration();
        if (allowed.isEmpty()) {
            config.setAllowedOriginPatterns(List.of("*"));
        } else {
            config.setAllowedOrigins(allowed);
        }
        config.setAllowedMethods(List.of("GET", "HEAD", "PUT", "PATCH", "POST", "DELETE"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private static void writeError(JsonMapper json, HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json.writeValueAsString(ApiException.body(message)));
    }
}
