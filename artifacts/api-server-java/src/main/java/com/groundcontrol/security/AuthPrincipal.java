package com.groundcontrol.security;

/**
 * Identidade autenticada extraída do JWT. {@code missionId} só é preenchido para
 * tokens de jogador (role USER), permitindo a checagem de posse em {@link Authz}.
 */
public record AuthPrincipal(String subject, String role, String missionId) {
}
