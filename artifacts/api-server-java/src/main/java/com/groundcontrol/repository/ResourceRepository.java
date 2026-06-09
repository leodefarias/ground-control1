package com.groundcontrol.repository;

import com.groundcontrol.model.ShipResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class ResourceRepository {

    private final JdbcTemplate jdbcTemplate;

    public ResourceRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<ShipResource> RESOURCE_ROW_MAPPER = (rs, rowNum) -> {
        ShipResource r = new ShipResource();
        r.setId(rs.getString("id"));
        r.setMissionId(rs.getString("mission_id"));
        r.setResourceKey(rs.getString("resource_key"));
        r.setCurrentValue(rs.getDouble("current_value"));
        r.setMaxValue(rs.getDouble("max_value"));
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        r.setUpdatedAt(updatedAt != null ? updatedAt.toInstant() : Instant.now());
        return r;
    };

    public List<ShipResource> findByMissionId(String missionId) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, resource_key, current_value, max_value, updated_at " +
                "FROM ship_resources WHERE mission_id = ?",
                RESOURCE_ROW_MAPPER, missionId);
    }

    public void insertAll(List<ShipResource> resources) {
        for (ShipResource resource : resources) {
            jdbcTemplate.update(
                    "INSERT INTO ship_resources (id, mission_id, resource_key, current_value, max_value, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?)",
                    resource.getId(),
                    resource.getMissionId(),
                    resource.getResourceKey(),
                    resource.getCurrentValue(),
                    resource.getMaxValue(),
                    resource.getUpdatedAt() != null ? Timestamp.from(resource.getUpdatedAt()) : Timestamp.from(Instant.now())
            );
        }
    }

    public void update(ShipResource resource) {
        jdbcTemplate.update(
                "UPDATE ship_resources SET current_value = ?, updated_at = ? WHERE id = ?",
                resource.getCurrentValue(),
                Timestamp.from(Instant.now()),
                resource.getId()
        );
    }
}
