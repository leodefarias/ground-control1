package com.groundcontrol.repository;

import com.groundcontrol.model.MissionEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class EventRepository {

    private final JdbcTemplate jdbcTemplate;

    public EventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<MissionEvent> EVENT_ROW_MAPPER = (rs, rowNum) -> {
        MissionEvent e = new MissionEvent();
        e.setId(rs.getString("id"));
        e.setMissionId(rs.getString("mission_id"));
        e.setTurnNumber(rs.getInt("turn_number"));
        e.setEventId(rs.getString("event_id"));
        e.setEventName(rs.getString("event_name"));
        e.setSeverity(rs.getString("severity"));
        e.setDescription(rs.getString("description"));
        e.setResolved(rs.getInt("is_resolved") == 1);
        e.setBlackout(rs.getInt("is_blackout") == 1);
        e.setResolvedBy(rs.getString("resolved_by"));
        e.setAffectedCrewId(rs.getString("affected_crew_id"));
        Timestamp occurredAt = rs.getTimestamp("occurred_at");
        e.setOccurredAt(occurredAt != null ? occurredAt.toInstant() : Instant.now());
        Timestamp deadlineAt = rs.getTimestamp("deadline_at");
        e.setDeadlineAt(deadlineAt != null ? deadlineAt.toInstant() : null);
        return e;
    };

    private static final String SELECT_COLUMNS =
            "SELECT id, mission_id, turn_number, event_id, event_name, severity, description, " +
            "is_resolved, is_blackout, resolved_by, affected_crew_id, occurred_at, deadline_at " +
            "FROM mission_events ";

    public List<MissionEvent> findUnresolvedByMissionId(String missionId) {
        return jdbcTemplate.query(
                SELECT_COLUMNS + "WHERE mission_id = ? AND is_resolved = 0",
                EVENT_ROW_MAPPER, missionId);
    }

    public List<MissionEvent> findExpired(String missionId) {
        return jdbcTemplate.query(
                SELECT_COLUMNS + "WHERE mission_id = ? AND is_resolved = 0 AND deadline_at < SYSTIMESTAMP",
                EVENT_ROW_MAPPER, missionId);
    }

    public MissionEvent findById(String id) {
        List<MissionEvent> results = jdbcTemplate.query(
                SELECT_COLUMNS + "WHERE id = ?",
                EVENT_ROW_MAPPER, id);
        return results.isEmpty() ? null : results.get(0);
    }

    public void insert(MissionEvent event) {
        jdbcTemplate.update(
                "INSERT INTO mission_events (id, mission_id, turn_number, event_id, event_name, severity, " +
                "description, is_resolved, is_blackout, resolved_by, affected_crew_id, occurred_at, deadline_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                event.getId(),
                event.getMissionId(),
                event.getTurnNumber(),
                event.getEventId(),
                event.getEventName(),
                event.getSeverity(),
                event.getDescription(),
                event.isResolved() ? 1 : 0,
                event.isBlackout() ? 1 : 0,
                event.getResolvedBy(),
                event.getAffectedCrewId(),
                event.getOccurredAt() != null ? Timestamp.from(event.getOccurredAt()) : Timestamp.from(Instant.now()),
                event.getDeadlineAt() != null ? Timestamp.from(event.getDeadlineAt()) : null
        );
    }

    public void markResolved(String id, String resolvedBy) {
        jdbcTemplate.update(
                "UPDATE mission_events SET is_resolved = 1, resolved_by = ? WHERE id = ?",
                resolvedBy, id);
    }

    public void markResolvedBySolarStorm(String missionId) {
        jdbcTemplate.update(
                "UPDATE mission_events SET is_resolved = 1, resolved_by = 'blackout_end' " +
                "WHERE mission_id = ? AND event_id = 'solar_storm' AND is_resolved = 0",
                missionId);
    }
}
