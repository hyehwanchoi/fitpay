package com.payments.config.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 요청마다 traceId를 붙인다. 로그, 응답 헤더, 오류 응답에 같은 값이 나온다. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2) // 추적 필터(+1) 바로 다음
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Trace-Id";
    public static final String KEY = "traceId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = MDC.get(KEY); // 추적 도구가 이미 넣어 두었다.
        if (traceId == null) {
            String given = request.getHeader(HEADER);
            traceId =
                    given != null && given.matches("[\\w-]{8,64}")
                            ? given
                            : UUID.randomUUID().toString().replace("-", "");
            MDC.put(KEY, traceId);
        }
        response.setHeader(HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }
}
