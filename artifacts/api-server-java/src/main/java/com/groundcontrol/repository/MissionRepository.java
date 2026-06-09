package com.groundcontrol.repository;

import com.groundcontrol.config.MissionNotFoundException;
import com.groundcontrol.model.Mission;
import com.groundcontrol.service.CryptoService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class MissionRepository {

    private final JdbcTemplate jdbcTemplate;
    private final CryptoService crypto;
    private final RowMapper<Mission> missionRowMapper;

    public MissionRepository(JdbcTemplate jdbcTemplate, CryptoService crypto) {
        this.jdbcTemplate = jdbcTemplate;
        this.crypto = crypto;
        this.missionRowMapper = buildRowMapper(crypto);
    }

    private static RowMapper<Mission> buildRowMapper(CryptoService crypto) {
        return (rs, rowNum) -> {
        Mission m = new Mission();
        m.setId(rs.getString("id"));
        // player_name é PII cifrada em repouso (slide 20) — decifra na leitura.
        m.setPlayerName(crypto.decrypt(rs.getString("player_name")));
        m.setMissionName(rs.getString("mission_name"));
        m.setCurrentTurn(rs.getInt("current_turn"));
        m.setCurrentSol(rs.getInt("current_sol"));
        m.setMissionDay(rs.getInt("mission_day"));
        m.setPhase(rs.getInt("phase"));
        m.setDistanceKm(rs.getDouble("distance_km"));
        m.setScore(rs.getDouble("score"));
        m.setInBlackout(rs.getInt("in_blackout") == 1);
        m.setBlackoutEndsAtTurn(rs.getObject("blackout_ends_at_turn") != null ? rs.getInt("blackout_ends_at_turn") : null);
        m.setStatus(rs.getString("status"));
        Timestamp startedAt = rs.getTimestamp("started_at");
        m.setStartedAt(startedAt != null ? startedAt.toInstant() : Instant.now());
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        m.setUpdatedAt(updatedAt != null ? updatedAt.toInstant() : Instant.now());
        return m;
        };
    }

    public Mission findById(String id) {
        List<Mission> results = jdbcTemplate.query(
                "SELECT id, player_name, mission_name, current_turn, current_sol, mission_day, phase, " +
                "distance_km, score, in_blackout, blackout_ends_at_turn, status, started_at, updated_at " +
                "FROM missions WHERE id = ?",
                missionRowMapper, id);
        if (results.isEmpty()) {
            throw new MissionNotFoundException("Missão não encontrada");
        }
        return results.get(0);
    }

    public List<Mission> findAllActive() {
        return jdbcTemplate.query(
                "SELECT id, player_name, mission_name, current_turn, current_sol, mission_day, phase, " +
                "distance_km, score, in_blackout, blackout_ends_at_turn, status, started_at, updated_at " +
                "FROM missions WHERE status = 'active'",
                missionRowMapper);
    }

    public void insert(Mission mission) {
        jdbcTemplate.update(
                "INSERT INTO missions (id, player_name, mission_name, current_turn, current_sol, mission_day, " +
                "phase, distance_km, score, in_blackout, blackout_ends_at_turn, status, started_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                mission.getId(),
                crypto.encrypt(mission.getPlayerName()), // cifra PII em repouso (slide 20)
                mission.getMissionName(),
                mission.getCurrentTurn(),
                mission.getCurrentSol(),
                mission.getMissionDay(),
                mission.getPhase(),
                mission.getDistanceKm(),
                mission.getScore(),
                mission.isInBlackout() ? 1 : 0,
                mission.getBlackoutEndsAtTurn(),
                mission.getStatus(),
                mission.getStartedAt() != null ? Timestamp.from(mission.getStartedAt()) : Timestamp.from(Instant.now()),
                mission.getUpdatedAt() != null ? Timestamp.from(mission.getUpdatedAt()) : Timestamp.from(Instant.now())
        );
    }

    // Pause only an active mission. Returns rows affected (0 = invalid transition).
    public int pauseMission(String id) {
        return jdbcTemplate.update(
                "UPDATE missions SET status = 'paused', updated_at = ? WHERE id = ? AND status = 'active'",
                Timestamp.from(Instant.now()), id);
    }

    // Resume a paused mission. Resets updated_at to now so the time accumulated
    // while paused does not trigger a burst of ticks. Returns rows affected.
    public int resumeMission(String id) {
        return jdbcTemplate.update(
                "UPDATE missions SET status = 'active', updated_at = ? WHERE id = ? AND status = 'paused'",
                Timestamp.from(Instant.now()), id);
    }

    public void update(Mission mission) {
        jdbcTemplate.update(
                "UPDATE missions SET current_turn = ?, current_sol = ?, mission_day = ?, phase = ?, " +
                "distance_km = ?, score = ?, in_blackout = ?, blackout_ends_at_turn = ?, status = ?, updated_at = ? " +
                "WHERE id = ?",
                mission.getCurrentTurn(),
                mission.getCurrentSol(),
                mission.getMissionDay(),
                mission.getPhase(),
                mission.getDistanceKm(),
                mission.getScore(),
                mission.isInBlackout() ? 1 : 0,
                mission.getBlackoutEndsAtTurn(),
                mission.getStatus(),
                Timestamp.from(Instant.now()),
                mission.getId()
        );
    }
}
