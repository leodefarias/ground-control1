package com.groundcontrol.service;

import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.model.CommMessage;
import com.groundcontrol.model.CrewMember;
import com.groundcontrol.model.MissionEvent;
import com.groundcontrol.model.Order;
import com.groundcontrol.model.ShipResource;
import com.groundcontrol.repository.CommsRepository;
import com.groundcontrol.repository.EventRepository;
import com.groundcontrol.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AutonomyEngineService {

    private final EventRepository eventRepository;
    private final OrderRepository orderRepository;
    private final CommsRepository commsRepository;
    private final EventEngineService eventEngineService;
    private final OpenAiService openAiService;

    public AutonomyEngineService(
            EventRepository eventRepository,
            OrderRepository orderRepository,
            CommsRepository commsRepository,
            EventEngineService eventEngineService,
            OpenAiService openAiService) {
        this.eventRepository    = eventRepository;
        this.orderRepository    = orderRepository;
        this.commsRepository    = commsRepository;
        this.eventEngineService = eventEngineService;
        this.openAiService      = openAiService;
    }

    // -------------------------------------------------------------------------
    // Result / delta types
    // -------------------------------------------------------------------------

    public static class AutonomyResult {
        public final boolean fired;
        public final int scoreDelta;
        public final Map<String, Double> resourceDeltas;
        public final List<CrewDelta> crewDeltas;

        public AutonomyResult(boolean fired, int scoreDelta,
                              Map<String, Double> resourceDeltas,
                              List<CrewDelta> crewDeltas) {
            this.fired          = fired;
            this.scoreDelta     = scoreDelta;
            this.resourceDeltas = resourceDeltas;
            this.crewDeltas     = crewDeltas;
        }

        public static AutonomyResult noop() {
            return new AutonomyResult(false, 0, Map.of(), List.of());
        }

        public static class CrewDelta {
            public final String crewId;         // "__all__" = apply to all crew
            public final double healthDelta;
            public final double moraleDelta;

            public CrewDelta(String crewId, double healthDelta, double moraleDelta) {
                this.crewId      = crewId;
                this.healthDelta = healthDelta;
                this.moraleDelta = moraleDelta;
            }
        }
    }

    private record AutonomyDeltas(Map<String, Double> resourceDeltas,
                                  List<AutonomyResult.CrewDelta> crewDeltas) {}

    // -------------------------------------------------------------------------
    // Main entry point
    // -------------------------------------------------------------------------

    /**
     * Check whether any active event has gone unaddressed long enough to trigger
     * autonomous crew action, and if so, apply it.
     *
     * Exact port of autonomyEngine.ts checkAndApplyAutonomy.
     */
    public AutonomyResult checkAndApplyAutonomy(
            String missionId,
            int currentTurn,
            double currentScore,
            boolean inBlackout,
            double distanceKm,
            List<CrewMember> crew,
            List<ShipResource> resources) {

        // 1. Blackout suppresses all autonomy
        if (inBlackout) {
            return AutonomyResult.noop();
        }

        // 2. Query unresolved events
        List<MissionEvent> activeEvents = eventRepository.findUnresolvedByMissionId(missionId);

        // 3. Nothing to act on
        if (activeEvents == null || activeEvents.isEmpty()) {
            return AutonomyResult.noop();
        }

        // 4. Only one autonomous action per turn
        if (commsRepository.hasAutonomousMessageThisTurn(missionId, currentTurn)) {
            return AutonomyResult.noop();
        }

        // 6. Collect crewIds
        List<String> crewIds = crew.stream().map(CrewMember::getCrewId).toList();

        // 7. One-way signal delay
        double signalMinutes = GameConstants.getSignalMinutes(distanceKm);

        // 8. Iterate events — first qualifying event fires autonomy
        for (MissionEvent event : activeEvents) {

            // a. Skip positive events
            if ("positive".equals(event.getSeverity())) {
                continue;
            }

            // b. Turns the event has been active
            int turnsActive = currentTurn - event.getTurnNumber();

            // c. Must have been active for at least AUTONOMY_TRIGGER_TURNS (2)
            if (turnsActive < GameConstants.AUTONOMY_TRIGGER_TURNS) {
                continue;
            }

            // d. Which order type resolves this event?
            String resolvingOrderType = eventEngineService.getEventResolvingOrder(event.getEventId());

            // e. Check whether a resolving (or emergency) order was already sent
            List<Order> ordersAfterEvent =
                    orderRepository.findActiveOrdersAfterTurn(missionId, event.getTurnNumber());

            boolean alreadyAddressed = ordersAfterEvent.stream().anyMatch(o ->
                    (resolvingOrderType != null && resolvingOrderType.equals(o.getOrderType()))
                    || "emergency".equals(o.getOrderType()));

            if (alreadyAddressed) {
                continue;
            }

            // g. Determine which crew member acts autonomously
            String autonomyCrewId = eventEngineService.getAutonomyCrewForEvent(event.getEventId(), crewIds);

            // h. Validate crew definition exists
            if (GameConstants.getCrewDef(autonomyCrewId) == null) {
                continue;
            }

            // i. Find the crew row from the live crew list
            CrewMember crewRow = crew.stream()
                    .filter(c -> autonomyCrewId.equals(c.getCrewId()))
                    .findFirst()
                    .orElse(null);
            if (crewRow == null) {
                continue;
            }

            // j. Generate the autonomous message via OpenAI
            String autonomyMsg = openAiService.generateAutonomyMessage(
                    crewRow, event, turnsActive, signalMinutes);

            // k. Persist the comm message
            CommMessage msg = new CommMessage(
                    UUID.randomUUID().toString(),
                    missionId,
                    currentTurn,
                    crewRow.getCrewName(),
                    crewRow.getRole(),
                    autonomyMsg,
                    true,   // isFromCrew
                    true,   // isAutonomous
                    currentTurn,
                    false,  // isRead
                    Instant.now());
            commsRepository.insert(msg);

            // m. Compute deltas and return result
            AutonomyDeltas deltas = computePartialFixDeltas(event, autonomyCrewId, resources);
            return new AutonomyResult(
                    true,
                    GameConstants.AUTONOMY_SCORE_PENALTY,
                    deltas.resourceDeltas(),
                    deltas.crewDeltas());
        }

        // 9. No event triggered autonomy
        return AutonomyResult.noop();
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Compute the partial-fix resource and crew deltas for a given event.
     */
    private AutonomyDeltas computePartialFixDeltas(
            MissionEvent event,
            String affectedCrewId,
            List<ShipResource> resources) {

        boolean hasSpareParts = resources.stream()
                .filter(r -> "spare_parts".equals(r.getResourceKey()))
                .mapToDouble(ShipResource::getCurrentValue)
                .sum() >= 1.0;

        boolean hasMedkits = resources.stream()
                .filter(r -> "medkits".equals(r.getResourceKey()))
                .mapToDouble(ShipResource::getCurrentValue)
                .sum() >= 1.0;

        Map<String, Double> resourceDeltas = new HashMap<>();
        List<AutonomyResult.CrewDelta> crewDeltas = new ArrayList<>();

        switch (event.getEventId()) {

            case "medical" -> {
                crewDeltas.add(new AutonomyResult.CrewDelta(affectedCrewId, 15.0, 0.0));
                if (hasMedkits) {
                    resourceDeltas.put("medkits", -1.0);
                }
            }

            case "psych_crisis", "psych_drift" -> {
                crewDeltas.add(new AutonomyResult.CrewDelta("__all__", 0.0, 12.0));
            }

            case "equipment_fail" -> {
                resourceDeltas.put("power", 8.0);
                if (hasSpareParts) {
                    resourceDeltas.put("spare_parts", -1.0);
                }
            }

            case "oxygen_leak" -> {
                resourceDeltas.put("oxygen", 10.0);
                if (hasSpareParts) {
                    resourceDeltas.put("spare_parts", -1.0);
                }
            }

            case "hull_breach" -> {
                resourceDeltas.put("oxygen", 6.0);
                if (hasSpareParts) {
                    resourceDeltas.put("spare_parts", -2.0);
                }
            }

            case "power_surge" -> {
                resourceDeltas.put("power", 10.0);
            }

            case "meteor_shower" -> {
                resourceDeltas.put("power", 5.0);
                resourceDeltas.put("fuel",  -2.0);
            }

            case "nav_error" -> {
                resourceDeltas.put("fuel", -3.0);
            }

            default -> {
                crewDeltas.add(new AutonomyResult.CrewDelta("__all__", 0.0, 5.0));
            }
        }

        return new AutonomyDeltas(resourceDeltas, crewDeltas);
    }
}
