package com.groundcontrol.repository;

import com.groundcontrol.model.AdvisorLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class AdvisorLogRepository {

    private final JdbcTemplate jdbcTemplate;

    public AdvisorLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(AdvisorLog log) {
        jdbcTemplate.update(
                "INSERT INTO advisor_logs (id, mission_id, turn_number, context_data, advice_text, risk_score, generated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                log.getId(),
                log.getMissionId(),
                log.getTurnNumber(),
                log.getContextData(),
                log.getAdviceText(),
                log.getRiskScore(),
                log.getGeneratedAt() != null ? Timestamp.from(log.getGeneratedAt()) : Timestamp.from(Instant.now())
        );
    }
}
