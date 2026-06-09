package com.groundcontrol.repository;

import com.groundcontrol.model.ChecklistItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ChecklistRepository {

    private final JdbcTemplate jdbcTemplate;

    public ChecklistRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<ChecklistItem> CHECKLIST_ROW_MAPPER = (rs, rowNum) -> {
        ChecklistItem item = new ChecklistItem();
        item.setId(rs.getString("id"));
        item.setMissionId(rs.getString("mission_id"));
        item.setSol(rs.getInt("sol"));
        item.setTaskId(rs.getString("task_id"));
        item.setTaskName(rs.getString("task_name"));
        item.setCompleted(rs.getInt("is_completed") == 1);
        item.setAssignedCrewId(rs.getString("assigned_crew_id"));
        return item;
    };

    public List<ChecklistItem> findByMissionId(String missionId) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, sol, task_id, task_name, is_completed, assigned_crew_id " +
                "FROM checklists WHERE mission_id = ?",
                CHECKLIST_ROW_MAPPER, missionId);
    }

    public void insert(ChecklistItem item) {
        jdbcTemplate.update(
                "INSERT INTO checklists (id, mission_id, sol, task_id, task_name, is_completed, assigned_crew_id) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)",
                item.getId(),
                item.getMissionId(),
                item.getSol(),
                item.getTaskId(),
                item.getTaskName(),
                item.isCompleted() ? 1 : 0,
                item.getAssignedCrewId()
        );
    }

    public void markCompleted(String missionId, String taskId) {
        jdbcTemplate.update(
                "UPDATE checklists SET is_completed = 1 WHERE mission_id = ? AND task_id = ? AND is_completed = 0",
                missionId, taskId);
    }

    public void assignCrew(String missionId, String taskId, String crewId) {
        jdbcTemplate.update(
                "UPDATE checklists SET assigned_crew_id = ? WHERE mission_id = ? AND task_id = ? AND is_completed = 0",
                crewId, missionId, taskId);
    }

    public void markCompletedById(String id, String missionId, String assignedCrewId) {
        if (assignedCrewId != null) {
            jdbcTemplate.update(
                    "UPDATE checklists SET is_completed = 1, assigned_crew_id = ? WHERE id = ? AND mission_id = ?",
                    assignedCrewId, id, missionId);
        } else {
            jdbcTemplate.update(
                    "UPDATE checklists SET is_completed = 1 WHERE id = ? AND mission_id = ?",
                    id, missionId);
        }
    }

    public void markCompletedByTaskIdCurrentSol(String missionId, String taskId, String assignedCrewId) {
        if (assignedCrewId != null) {
            jdbcTemplate.update(
                    "UPDATE checklists SET is_completed = 1, assigned_crew_id = ? " +
                    "WHERE mission_id = ? AND task_id = ? AND is_completed = 0 " +
                    "AND sol = (SELECT MAX(sol) FROM checklists WHERE mission_id = ? AND task_id = ? AND is_completed = 0)",
                    assignedCrewId, missionId, taskId, missionId, taskId);
        } else {
            jdbcTemplate.update(
                    "UPDATE checklists SET is_completed = 1 " +
                    "WHERE mission_id = ? AND task_id = ? AND is_completed = 0 " +
                    "AND sol = (SELECT MAX(sol) FROM checklists WHERE mission_id = ? AND task_id = ? AND is_completed = 0)",
                    missionId, taskId, missionId, taskId);
        }
    }

    public void assignCrewById(String id, String missionId, String crewId) {
        jdbcTemplate.update(
                "UPDATE checklists SET assigned_crew_id = ? WHERE id = ? AND mission_id = ? AND is_completed = 0",
                crewId, id, missionId);
    }

    public void assignCrewByTaskIdCurrentSol(String missionId, String taskId, String crewId) {
        jdbcTemplate.update(
                "UPDATE checklists SET assigned_crew_id = ? " +
                "WHERE mission_id = ? AND task_id = ? AND is_completed = 0 AND assigned_crew_id IS NULL " +
                "AND sol = (SELECT MAX(sol) FROM checklists WHERE mission_id = ? AND task_id = ? " +
                "AND is_completed = 0 AND assigned_crew_id IS NULL)",
                crewId, missionId, taskId, missionId, taskId);
    }
}
