package com.groundcontrol.repository;

import com.groundcontrol.model.CrewMember;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class CrewRepository {

    private final JdbcTemplate jdbcTemplate;

    public CrewRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<CrewMember> CREW_ROW_MAPPER = (rs, rowNum) -> {
        CrewMember c = new CrewMember();
        c.setId(rs.getString("id"));
        c.setMissionId(rs.getString("mission_id"));
        c.setCrewId(rs.getString("crew_id"));
        c.setCrewName(rs.getString("crew_name"));
        c.setRole(rs.getString("role"));
        c.setHealth(rs.getDouble("health"));
        c.setMorale(rs.getDouble("morale"));
        c.setFatigue(rs.getDouble("fatigue"));
        c.setStatus(rs.getString("status"));
        c.setCurrentTaskId(rs.getString("current_task_id"));
        c.setCurrentOrderId(rs.getString("current_order_id"));
        c.setTaskEndsAtTurn(rs.getObject("task_ends_at_turn") != null ? rs.getInt("task_ends_at_turn") : null);
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        c.setUpdatedAt(updatedAt != null ? updatedAt.toInstant() : Instant.now());
        return c;
    };

    public List<CrewMember> findByMissionId(String missionId) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, crew_id, crew_name, role, health, morale, fatigue, status, " +
                "current_task_id, current_order_id, task_ends_at_turn, updated_at " +
                "FROM crew_status WHERE mission_id = ?",
                CREW_ROW_MAPPER, missionId);
    }

    public void insertAll(List<CrewMember> crew) {
        for (CrewMember member : crew) {
            jdbcTemplate.update(
                    "INSERT INTO crew_status (id, mission_id, crew_id, crew_name, role, health, morale, fatigue, " +
                    "status, current_task_id, current_order_id, task_ends_at_turn, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    member.getId(),
                    member.getMissionId(),
                    member.getCrewId(),
                    member.getCrewName(),
                    member.getRole(),
                    member.getHealth(),
                    member.getMorale(),
                    member.getFatigue(),
                    member.getStatus(),
                    member.getCurrentTaskId(),
                    member.getCurrentOrderId(),
                    member.getTaskEndsAtTurn(),
                    member.getUpdatedAt() != null ? Timestamp.from(member.getUpdatedAt()) : Timestamp.from(Instant.now())
            );
        }
    }

    public void update(CrewMember member) {
        jdbcTemplate.update(
                "UPDATE crew_status SET health = ?, morale = ?, fatigue = ?, status = ?, " +
                "current_task_id = ?, current_order_id = ?, task_ends_at_turn = ?, updated_at = ? " +
                "WHERE id = ?",
                member.getHealth(),
                member.getMorale(),
                member.getFatigue(),
                member.getStatus(),
                member.getCurrentTaskId(),
                member.getCurrentOrderId(),
                member.getTaskEndsAtTurn(),
                Timestamp.from(Instant.now()),
                member.getId()
        );
    }
}
