package com.groundcontrol.repository;

import com.groundcontrol.model.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Repository
public class OrderRepository {

    private final JdbcTemplate jdbcTemplate;

    public OrderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<Order> ORDER_ROW_MAPPER = (rs, rowNum) -> {
        Order o = new Order();
        o.setId(rs.getString("id"));
        o.setMissionId(rs.getString("mission_id"));
        o.setOrderType(rs.getString("order_type"));
        o.setOrderName(rs.getString("order_name"));
        o.setTargetCrewId(rs.getString("target_crew_id"));
        o.setTargetChecklistId(rs.getString("target_checklist_id"));
        o.setTargetEventId(rs.getString("target_event_id"));
        o.setExecutesAtTurn(rs.getInt("executes_at_turn"));
        o.setSentTurn(rs.getInt("sent_turn"));
        o.setStatus(rs.getString("status"));
        o.setResultText(rs.getString("result_text"));
        Timestamp sentAt = rs.getTimestamp("sent_at");
        o.setSentAt(sentAt != null ? sentAt.toInstant() : Instant.now());
        Timestamp executedAt = rs.getTimestamp("executed_at");
        o.setExecutedAt(executedAt != null ? executedAt.toInstant() : null);
        o.setDurationTurns(rs.getInt("duration_turns"));
        return o;
    };

    public List<Order> findByMissionIdAndStatusIn(String missionId, List<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return List.of();
        }
        String placeholders = statuses.stream().map(s -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns " +
                "FROM orders_queue WHERE mission_id = ? AND status IN (" + placeholders + ")";
        Object[] params = new Object[1 + statuses.size()];
        params[0] = missionId;
        for (int i = 0; i < statuses.size(); i++) {
            params[i + 1] = statuses.get(i);
        }
        return jdbcTemplate.query(sql, ORDER_ROW_MAPPER, params);
    }

    public List<Order> findPendingReadyToExecute(String missionId, int currentTurn) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns " +
                "FROM orders_queue WHERE mission_id = ? AND status = 'pending' AND executes_at_turn <= ?",
                ORDER_ROW_MAPPER, missionId, currentTurn);
    }

    public void insert(Order order) {
        jdbcTemplate.update(
                "INSERT INTO orders_queue (id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                order.getId(),
                order.getMissionId(),
                order.getOrderType(),
                order.getOrderName(),
                order.getTargetCrewId(),
                order.getTargetChecklistId(),
                order.getTargetEventId(),
                order.getExecutesAtTurn(),
                order.getSentTurn(),
                order.getStatus(),
                order.getResultText(),
                order.getSentAt() != null ? Timestamp.from(order.getSentAt()) : Timestamp.from(Instant.now()),
                order.getExecutedAt() != null ? Timestamp.from(order.getExecutedAt()) : null,
                order.getDurationTurns()
        );
    }

    public void update(Order order) {
        jdbcTemplate.update(
                "UPDATE orders_queue SET status = ?, result_text = ?, executed_at = ? WHERE id = ?",
                order.getStatus(),
                order.getResultText(),
                order.getExecutedAt() != null ? Timestamp.from(order.getExecutedAt()) : null,
                order.getId()
        );
    }

    /**
     * Return all orders for a mission sent after a given turn that are not failed.
     * Used by AutonomyEngineService to detect whether a resolving order was already dispatched.
     */
    public List<Order> findActiveOrdersAfterTurn(String missionId, int afterTurn) {
        return jdbcTemplate.query(
                "SELECT id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns " +
                "FROM orders_queue WHERE mission_id = ? AND sent_turn > ? AND status != 'failed'",
                ORDER_ROW_MAPPER, missionId, afterTurn);
    }

    public Order findById(String id) {
        List<Order> results = jdbcTemplate.query(
                "SELECT id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns " +
                "FROM orders_queue WHERE id = ?",
                ORDER_ROW_MAPPER, id);
        return results.isEmpty() ? null : results.get(0);
    }

    public Order findExecutingByCrewIdAndType(String missionId, String crewId, String orderType) {
        List<Order> results = jdbcTemplate.query(
                "SELECT id, mission_id, order_type, order_name, target_crew_id, target_checklist_id, " +
                "target_event_id, executes_at_turn, sent_turn, status, result_text, sent_at, executed_at, duration_turns " +
                "FROM orders_queue WHERE mission_id = ? AND target_crew_id = ? AND order_type = ? " +
                "AND status = 'executing' ORDER BY sent_at ASC",
                ORDER_ROW_MAPPER, missionId, crewId, orderType);
        return results.isEmpty() ? null : results.get(0);
    }
}
