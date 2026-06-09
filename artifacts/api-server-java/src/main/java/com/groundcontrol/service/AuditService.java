package com.groundcontrol.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/**
 * Trilha de auditoria para ações críticas — "quem fez o quê, quando e onde" (slide 26).
 * Persiste em audit_log e emite log estruturado (com traceId via MDC) em paralelo,
 * para que SIEM/observabilidade consigam alertar mesmo sem acesso ao banco.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger("AUDIT");

    private final JdbcTemplate jdbcTemplate;

    public AuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * @param actor   quem agiu (username, missionId ou "anon")
     * @param action  ação (ex.: LOGIN_SUCCESS, ORDER_SEND)
     * @param target  recurso alvo (ex.: missionId, eventId)
     * @param ip      IP de origem
     * @param outcome SUCCESS / FAILURE / DENIED
     */
    public void record(String actor, String action, String target, String ip, String outcome) {
        log.info("audit action={} actor={} target={} ip={} outcome={}",
                action, actor, target, ip, outcome);
        try {
            jdbcTemplate.update(
                    "INSERT INTO audit_log (id, actor, action, target, ip, outcome, created_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID().toString(), actor, action, target, ip, outcome,
                    Timestamp.from(Instant.now()));
        } catch (Exception e) {
            // Auditoria nunca pode derrubar a requisição de negócio.
            log.warn("Falha ao persistir audit_log: {}", e.getMessage());
        }
    }
}
