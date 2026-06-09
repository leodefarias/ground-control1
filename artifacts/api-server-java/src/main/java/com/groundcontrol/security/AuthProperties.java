package com.groundcontrol.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Usuários de operação (Admin / Analista) para o endpoint /auth/login.
 * As senhas ficam armazenadas como hash bcrypt (slide 20) — nunca em texto puro.
 * Configurável via app.auth.users no application.yaml / env.
 */
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    private List<UserCred> users = new ArrayList<>();

    public List<UserCred> getUsers() {
        return users;
    }

    public void setUsers(List<UserCred> users) {
        this.users = users;
    }

    public static class UserCred {
        private String username;
        /** Hash bcrypt da senha (ex.: $2a$10$...). */
        private String passwordHash;
        /** ADMIN ou ANALISTA. */
        private String role;

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPasswordHash() { return passwordHash; }
        public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }
}
