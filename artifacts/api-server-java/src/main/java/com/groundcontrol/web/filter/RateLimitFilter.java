package com.groundcontrol.web.filter;

import com.groundcontrol.service.AuditService;
import com.groundcontrol.web.HttpUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * Rate limiting por IP (slide 17): mitiga DoS, brute force e abuso repetitivo.
 * Janela fixa de 1 minuto em cache em memória (Caffeine). /auth/login tem limite
 * bem mais estrito (anti brute-force) e cruzamento do limite é auditado.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private final int globalPerMin;
    private final int loginPerMin;
    private final AuditService audit;
    private final ObjectMapper objectMapper;

    private final Cache<String, Window> windows = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(2))
            .maximumSize(100_000)
            .build();

    public RateLimitFilter(
            @Value("${app.ratelimit.global-per-min:120}") int globalPerMin,
            @Value("${app.ratelimit.login-per-min:5}") int loginPerMin,
            AuditService audit,
            ObjectMapper objectMapper) {
        this.globalPerMin = globalPerMin;
        this.loginPerMin = loginPerMin;
        this.audit = audit;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String ip = HttpUtils.clientIp(request);
        boolean isLogin = "POST".equalsIgnoreCase(request.getMethod())
                && request.getRequestURI().endsWith("/auth/login");

        int limit = isLogin ? loginPerMin : globalPerMin;
        String key = (isLogin ? "login:" : "global:") + ip;

        if (count(key) > limit) {
            if (isLogin) {
                audit.record(ip, "LOGIN_RATE_LIMIT", "auth", ip, "DENIED");
                log.warn("Possível brute-force: IP {} excedeu {} tentativas de login/min", ip, loginPerMin);
            }
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(objectMapper.writeValueAsString(
                    Map.of("error", "Muitas requisições — tente novamente em instantes")));
            return;
        }
        chain.doFilter(request, response);
    }

    /** Incrementa e devolve a contagem na janela de 1 minuto vigente para a chave. */
    private int count(String key) {
        long currentMinute = System.currentTimeMillis() / 60_000L;
        Window w = windows.get(key, k -> new Window(currentMinute));
        synchronized (w) {
            if (w.minute != currentMinute) {
                w.minute = currentMinute;
                w.hits.set(0);
            }
            return w.hits.incrementAndGet();
        }
    }

    private static final class Window {
        long minute;
        final AtomicInteger hits = new AtomicInteger(0);
        Window(long minute) { this.minute = minute; }
    }
}
