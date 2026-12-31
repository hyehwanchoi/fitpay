package com.payments.config.security;

import com.payments.common.ErrorCode;
import com.payments.config.web.TraceIdFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class SecurityConfig {

    private final ObjectMapper json;

    SecurityConfig(ObjectMapper json) {
        this.json = json;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.addFilterAfter(new MemberLogFilter(), AuthorizationFilter.class)
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        a ->
                                a.requestMatchers(
                                                HttpMethod.POST,
                                                "/api/v1/members",
                                                "/api/v1/auth/login",
                                                "/api/v1/auth/refresh")
                                        .permitAll()
                                        .requestMatchers(
                                                HttpMethod.GET,
                                                "/api/v1/products/**",
                                                "/actuator/health/**")
                                        .permitAll()
                                        // 서비스끼리만 부르는 주소. 바깥에서는 게이트웨이가 막는다.
                                        .requestMatchers("/internal/**")
                                        .permitAll()
                                        .requestMatchers("/api/v1/admin/**")
                                        .hasRole("ADMIN")
                                        .anyRequest()
                                        .authenticated())
                .oauth2ResourceServer(
                        o ->
                                o.jwt(j -> j.jwtAuthenticationConverter(roles()))
                                        .authenticationEntryPoint(
                                                (req, res, e) ->
                                                        write(res, ErrorCode.AUTH_UNAUTHORIZED))
                                        .accessDeniedHandler(
                                                (req, res, e) ->
                                                        write(res, ErrorCode.AUTH_FORBIDDEN)))
                .exceptionHandling(
                        x ->
                                x.authenticationEntryPoint(
                                                (req, res, e) ->
                                                        write(res, ErrorCode.AUTH_UNAUTHORIZED))
                                        .accessDeniedHandler(
                                                (req, res, e) ->
                                                        write(res, ErrorCode.AUTH_FORBIDDEN)))
                .build();
    }

    private static JwtAuthenticationConverter roles() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(
                jwt -> List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role"))));
        return converter;
    }

    private void write(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.status());
        response.setContentType("application/problem+json;charset=UTF-8");
        json.writeValue(
                response.getOutputStream(),
                Map.of(
                        "title",
                        code.message(),
                        "status",
                        code.status(),
                        "code",
                        code.name(),
                        "traceId",
                        String.valueOf(MDC.get(TraceIdFilter.KEY))));
    }
}
