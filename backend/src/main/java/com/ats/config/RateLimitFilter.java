package com.ats.config;

import com.ats.programs.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limits how often one address can call the public forms, in windows of ten minutes.
 * Behind a proxy or load balancer, set server.forward-headers-strategy so visitors are told apart.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Map<String, Integer> LIMITS = Map.of(
        "/api/v1/auth/google", 30,
        "/api/v1/auth/session", 30,
        "/api/v1/leads", 15,
        "/api/v1/chat/lead", 15,
        "/api/v1/counselling-requests", 15,
        "/api/v1/privacy/requests", 10,
        "/api/v1/resume-assessments", 25,
        "/api/v1/chatbot/message", 60);

    private final ObjectMapper objectMapper;
    private final Cache<String, AtomicInteger> counts = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(10)).maximumSize(50_000).build();

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Integer limit = "POST".equals(request.getMethod()) ? LIMITS.get(request.getRequestURI()) : null;
        if (enabled && limit != null) {
            String key = request.getRemoteAddr() + ' ' + request.getRequestURI();
            if (counts.get(key, k -> new AtomicInteger()).incrementAndGet() > limit) {
                response.setStatus(429);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(),
                    ApiResponse.error("Too many requests. Please wait a few minutes and try again."));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
