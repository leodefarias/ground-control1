package com.groundcontrol.web;

import jakarta.servlet.http.HttpServletRequest;

/** Utilidades HTTP compartilhadas pelos controllers/filtros. */
public final class HttpUtils {

    private HttpUtils() {}

    /** IP do cliente, respeitando X-Forwarded-For quando atrás de proxy/reverse-proxy TLS. */
    public static String clientIp(HttpServletRequest request) {
        String fwd = request.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) {
            return fwd.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
