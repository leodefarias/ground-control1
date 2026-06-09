package com.groundcontrol.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Checagens de autorização de granularidade fina (privilégio mínimo — slide 14).
 * RBAC grosso fica no SecurityConfig; aqui validamos a POSSE do recurso: um jogador
 * (role USER) só acessa a própria missão; ANALISTA/ADMIN acessam qualquer uma.
 */
public final class Authz {

    public static final String USER = "USER";
    public static final String ANALISTA = "ANALISTA";
    public static final String ADMIN = "ADMIN";

    private Authz() {}

    public static AuthPrincipal current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthPrincipal p)) {
            throw new AccessDeniedException("Não autenticado");
        }
        return p;
    }

    /** Garante que o chamador pode operar sobre {@code missionId}. */
    public static void assertMissionAccess(String missionId) {
        AuthPrincipal p = current();
        if (ADMIN.equals(p.role()) || ANALISTA.equals(p.role())) {
            return;
        }
        if (USER.equals(p.role()) && missionId != null && missionId.equals(p.missionId())) {
            return;
        }
        throw new AccessDeniedException("Acesso negado a esta missão");
    }
}
