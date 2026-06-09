package com.groundcontrol.web;

import com.groundcontrol.config.BadRequestException;
import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.constants.OrderDefinition;
import com.groundcontrol.constants.PhaseDef;
import com.groundcontrol.model.Mission;
import com.groundcontrol.model.Order;
import com.groundcontrol.repository.MissionRepository;
import com.groundcontrol.repository.OrderRepository;
import com.groundcontrol.security.Authz;
import com.groundcontrol.service.AuditService;
import com.groundcontrol.service.IdempotencyService;
import com.groundcontrol.web.dto.SendOrderRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@RestController
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final MissionRepository missionRepo;
    private final OrderRepository orderRepo;
    private final IdempotencyService idempotency;
    private final AuditService audit;

    public OrderController(MissionRepository missionRepo, OrderRepository orderRepo,
                           IdempotencyService idempotency, AuditService audit) {
        this.missionRepo = missionRepo;
        this.orderRepo = orderRepo;
        this.idempotency = idempotency;
        this.audit = audit;
    }

    @PostMapping("/orders/send")
    public Map<String, Object> sendOrder(@Valid @RequestBody SendOrderRequest req,
                                          @RequestHeader(value = "Idempotency-Key", required = false) String idemKey,
                                          HttpServletRequest http) {
        String missionId = req.missionId();
        Authz.assertMissionAccess(missionId);

        // Idempotency: reenvio com a mesma chave devolve a 1ª resposta (slide 17).
        String scopedKey = idemKey != null ? missionId + ":" + idemKey : null;
        Optional<Object> cached = idempotency.get(scopedKey);
        if (cached.isPresent()) {
            //noinspection unchecked
            return (Map<String, Object>) cached.get();
        }

        String orderType = req.orderType();
        log.info("Ordem recebida: type={} mission={}", orderType, missionId);

        Mission mission = missionRepo.findById(missionId);

        if (mission.isInBlackout()) {
            throw new BadRequestException("BLACKOUT ATIVO: comunicação suspensa");
        }
        if ("game_over".equals(mission.getStatus())) {
            throw new BadRequestException("Missão encerrada");
        }

        // order_type validado contra o enum de tipos (slide 8 — normalização por enum).
        OrderDefinition orderDef = GameConstants.ORDER_TYPES.stream()
                .filter(o -> o.id().equals(orderType))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Tipo de ordem inválido"));

        PhaseDef phaseDef = GameConstants.getPhaseDef(mission.getPhase());
        int commDelay = phaseDef.commDelay();
        int executesAtTurn = mission.getCurrentTurn() + commDelay;

        Order order = new Order();
        order.setId(UUID.randomUUID().toString());
        order.setMissionId(missionId);
        order.setOrderType(orderType);
        order.setOrderName(orderDef.name());
        order.setTargetCrewId(req.targetCrewId());
        order.setTargetChecklistId(req.checklistId());
        order.setTargetEventId(req.eventId());
        order.setExecutesAtTurn(executesAtTurn);
        order.setSentTurn(mission.getCurrentTurn());
        order.setStatus("pending");
        order.setResultText(null);
        order.setSentAt(Instant.now());
        order.setExecutedAt(null);
        order.setDurationTurns(orderDef.durationTurns());
        orderRepo.insert(order);

        Order saved = orderRepo.findById(order.getId());
        Map<String, Object> result = orderToMap(saved);
        result.put("turnsUntilExecution", commDelay);

        idempotency.put(scopedKey, result);
        audit.record(missionId, "ORDER_SEND", orderType, HttpUtils.clientIp(http), "SUCCESS");
        return result;
    }

    @GetMapping("/orders/{missionId}")
    public Map<String, Object> getOrders(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        Mission mission = missionRepo.findById(missionId);

        List<Order> allOrders = orderRepo.findByMissionIdAndStatusIn(
                missionId, List.of("pending", "executing", "completed", "failed"));

        // Sort by sentAt DESC
        allOrders.sort(Comparator.comparing(Order::getSentAt, Comparator.nullsLast(Comparator.reverseOrder())));

        int currentTurn = mission.getCurrentTurn();

        List<Map<String, Object>> pending = allOrders.stream()
                .filter(o -> "pending".equals(o.getStatus()))
                .map(o -> {
                    Map<String, Object> m = orderToMap(o);
                    m.put("turnsUntilExecution", Math.max(0, o.getExecutesAtTurn() - currentTurn));
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> executing = allOrders.stream()
                .filter(o -> "executing".equals(o.getStatus()))
                .map(o -> {
                    Map<String, Object> m = orderToMap(o);
                    m.put("turnsUntilExecution", 0);
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> completed = allOrders.stream()
                .filter(o -> "completed".equals(o.getStatus()))
                .limit(10)
                .map(o -> {
                    Map<String, Object> m = orderToMap(o);
                    m.put("turnsUntilExecution", 0);
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> failed = allOrders.stream()
                .filter(o -> "failed".equals(o.getStatus()))
                .limit(10)
                .map(o -> {
                    Map<String, Object> m = orderToMap(o);
                    m.put("turnsUntilExecution", 0);
                    return m;
                }).collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("pending", pending);
        response.put("executing", executing);
        response.put("completed", completed);
        response.put("failed", failed);
        return response;
    }

    private Map<String, Object> orderToMap(Order o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("missionId", o.getMissionId());
        m.put("orderType", o.getOrderType());
        m.put("orderName", o.getOrderName());
        m.put("targetCrewId", o.getTargetCrewId());
        m.put("targetChecklistId", o.getTargetChecklistId());
        m.put("targetEventId", o.getTargetEventId());
        m.put("executesAtTurn", o.getExecutesAtTurn());
        m.put("sentTurn", o.getSentTurn());
        m.put("status", o.getStatus());
        m.put("resultText", o.getResultText());
        m.put("sentAt", o.getSentAt());
        m.put("executedAt", o.getExecutedAt());
        m.put("durationTurns", o.getDurationTurns());
        return m;
    }
}
