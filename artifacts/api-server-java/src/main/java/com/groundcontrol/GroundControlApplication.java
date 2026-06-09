package com.groundcontrol;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Exclui o UserDetailsService default do Spring Security (usuário/senha gerados em
// memória): a API usa JWT stateless via SecurityConfig, não autenticação por formulário.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
public class GroundControlApplication {

    public static void main(String[] args) {
        // Convert ORACLE_CONNECT_STRING to JDBC URL before Spring binds DataSource
        String connectString = System.getenv("ORACLE_CONNECT_STRING");
        if (connectString != null && !connectString.isBlank() && System.getenv("ORACLE_JDBC_URL") == null) {
            System.setProperty("ORACLE_JDBC_URL", "jdbc:oracle:thin:@" + connectString);
        }
        SpringApplication.run(GroundControlApplication.class, args);
    }
}
