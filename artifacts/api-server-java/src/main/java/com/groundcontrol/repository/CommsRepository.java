package com.groundcontrol.repository;

import com.groundcontrol.model.CommMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class CommsRepository {

    private final JdbcTemplate jdbcTemplate;

    public CommsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<CommMessage> COMM_ROW_MAPPER = (rs, rowNum) -> {
        CommMessage m = new CommMessage();
        m.setId(rs.getString("id"));
        m.setMissionId(rs.getString("mission_id"));
        m.setTurnNumber(rs.getInt("turn_number"));
        m.setSender(rs.getString("sender"));
        m.setSenderRole(rs.getString("sender_role"));
        m.setMessage(rs.getString("message"));
        m.setFromCrew(rs.getInt("is_from_crew") == 1);
        m.setAutonomous(rs.getInt("is_autonomous") == 1);
        m.setArrivesAtTurn(rs.getInt("arrives_at_turn"));
        m.setRead(rs.getInt("is_read") == 1);
        Timestamp sentAt = rs.getTimestamp("sent_at");
        m.setSentAt(sentAt != null ? sentAt.toInstant() : Instant.now());
        return m;
    };

    public List<CommMessage> findByMissionIdAndArrivedByTurn(String missionId, int currentTurn) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, turn_number, sender, sender_role, message, is_from_crew, " +
                "is_autonomous, arrives_at_turn, is_read, sent_at " +
                "FROM comms_log WHERE mission_id = ? AND arrives_at_turn <= ? ORDER BY sent_at DESC",
                COMM_ROW_MAPPER, missionId, currentTurn);
    }

    public void insert(CommMessage msg) {
        jdbcTemplate.update(
                "INSERT INTO comms_log (id, mission_id, turn_number, sender, sender_role, message, " +
                "is_from_crew, is_autonomous, arrives_at_turn, is_read, sent_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                msg.getId(),
                msg.getMissionId(),
                msg.getTurnNumber(),
                msg.getSender(),
                msg.getSenderRole(),
                msg.getMessage(),
                msg.isFromCrew() ? 1 : 0,
                msg.isAutonomous() ? 1 : 0,
                msg.getArrivesAtTurn(),
                msg.isRead() ? 1 : 0,
                msg.getSentAt() != null ? Timestamp.from(msg.getSentAt()) : Timestamp.from(Instant.now())
        );
    }

    public void markReadUpToTurn(String missionId, int currentTurn) {
        jdbcTemplate.update(
                "UPDATE comms_log SET is_read = 1 WHERE mission_id = ? AND arrives_at_turn <= ? AND is_read = 0",
                missionId, currentTurn);
    }

    public boolean hasAutonomousMessageThisTurn(String missionId, int turnNumber) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM comms_log WHERE mission_id = ? AND is_autonomous = 1 AND turn_number = ?",
                Integer.class, missionId, turnNumber);
        return count != null && count > 0;
    }
}
