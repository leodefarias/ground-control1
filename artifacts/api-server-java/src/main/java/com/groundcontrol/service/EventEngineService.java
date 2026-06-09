package com.groundcontrol.service;

import com.groundcontrol.constants.EventDefinition;
import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.model.MissionEvent;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EventEngineService {

    // DEADLINE_MS — in real milliseconds
    private static final long DEADLINE_CRITICAL_MS = 15 * 60 * 1000L;  // 15 minutes
    private static final long DEADLINE_HIGH_MS     = 25 * 60 * 1000L;  // 25 minutes
    private static final long DEADLINE_MEDIUM_MS   = 40 * 60 * 1000L;  // 40 minutes

    // EVENT_WEIGHTS_BY_PHASE — exact weights ported from eventEngine.ts
    private static final Map<Integer, Map<String, Integer>> EVENT_WEIGHTS_BY_PHASE;

    static {
        EVENT_WEIGHTS_BY_PHASE = new java.util.HashMap<>();

        Map<String, Integer> phase1 = new LinkedHashMap<>();
        phase1.put("equipment_fail", 2);
        phase1.put("meteor_shower",  2);
        phase1.put("power_surge",    2);
        phase1.put("good_news",      3);
        phase1.put("earth_message",  3);
        phase1.put("nav_error",      1);
        EVENT_WEIGHTS_BY_PHASE.put(1, phase1);

        Map<String, Integer> phase2 = new LinkedHashMap<>();
        phase2.put("equipment_fail", 3);
        phase2.put("medical",        2);
        phase2.put("psych_crisis",   3);
        phase2.put("nav_error",      2);
        phase2.put("solar_storm",    1);
        phase2.put("oxygen_leak",    1);
        phase2.put("meteor_shower",  2);
        phase2.put("power_surge",    2);
        phase2.put("good_news",      2);
        phase2.put("earth_message",  2);
        EVENT_WEIGHTS_BY_PHASE.put(2, phase2);

        Map<String, Integer> phase3 = new LinkedHashMap<>();
        phase3.put("equipment_fail", 3);
        phase3.put("medical",        3);
        phase3.put("psych_crisis",   4);
        phase3.put("psych_drift",    3);
        phase3.put("nav_error",      2);
        phase3.put("solar_storm",    2);
        phase3.put("oxygen_leak",    2);
        phase3.put("hull_breach",    1);
        phase3.put("good_news",      1);
        EVENT_WEIGHTS_BY_PHASE.put(3, phase3);

        Map<String, Integer> phase4 = new LinkedHashMap<>();
        phase4.put("equipment_fail", 3);
        phase4.put("medical",        3);
        phase4.put("psych_crisis",   5);
        phase4.put("psych_drift",    4);
        phase4.put("solar_storm",    2);
        phase4.put("oxygen_leak",    3);
        phase4.put("hull_breach",    2);
        phase4.put("nav_error",      2);
        phase4.put("good_news",      1);
        EVENT_WEIGHTS_BY_PHASE.put(4, phase4);
    }

    /**
     * Inner record exposed publicly so callers can use the result type.
     */
    public record EventModifiers(double oxygenMod, double powerMod, double crewHealthPenaltyPerTurn) {}

    /**
     * Trigger a random event based on phase weights, excluding already-unresolved events.
     * Exact port of eventEngine.ts triggerRandomEvent.
     */
    public MissionEvent triggerRandomEvent(
            String missionId,
            int turnNumber,
            int phase,
            List<String> unresolvedEventIds,
            List<String> crewIds) {

        // 1. Get weights for phase (default phase 1 if phase <= 0)
        int effectivePhase = (phase <= 0) ? 1 : phase;
        Map<String, Integer> phaseWeights = EVENT_WEIGHTS_BY_PHASE.getOrDefault(
                effectivePhase, EVENT_WEIGHTS_BY_PHASE.get(1));

        // 2. Filter candidates: remove any event ID already in unresolvedEventIds
        Map<String, Integer> candidates = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : phaseWeights.entrySet()) {
            if (!unresolvedEventIds.contains(entry.getKey())) {
                candidates.put(entry.getKey(), entry.getValue());
            }
        }

        // 3. If no candidates remain, return null
        if (candidates.isEmpty()) {
            return null;
        }

        // 4. Calculate totalWeight
        int totalWeight = candidates.values().stream().mapToInt(Integer::intValue).sum();

        // 5. Weighted random selection
        double rand = Math.random() * totalWeight;
        double accumulated = 0;
        String selectedEventId = null;
        for (Map.Entry<String, Integer> entry : candidates.entrySet()) {
            accumulated += entry.getValue();
            if (rand < accumulated) {
                selectedEventId = entry.getKey();
                break;
            }
        }
        // Fallback: last candidate (floating-point edge case)
        if (selectedEventId == null) {
            List<String> keys = new ArrayList<>(candidates.keySet());
            selectedEventId = keys.get(keys.size() - 1);
        }

        // 7. affectedCrewId for medical / psych_drift
        String affectedCrewId = null;
        if (("medical".equals(selectedEventId) || "psych_drift".equals(selectedEventId))
                && crewIds != null && !crewIds.isEmpty()) {
            int idx = (int) (Math.random() * crewIds.size());
            affectedCrewId = crewIds.get(idx);
        }

        // 8. Get EventDefinition
        EventDefinition def = GameConstants.getEventDef(selectedEventId);
        if (def == null) {
            return null;
        }

        // 9. Calculate deadlineAt
        Instant deadlineAt = null;
        String severity = def.severity();
        if ("critical".equals(severity)) {
            deadlineAt = Instant.now().plusMillis(DEADLINE_CRITICAL_MS);
        } else if ("high".equals(severity)) {
            deadlineAt = Instant.now().plusMillis(DEADLINE_HIGH_MS);
        } else if ("medium".equals(severity)) {
            deadlineAt = Instant.now().plusMillis(DEADLINE_MEDIUM_MS);
        }
        // positive / blackout → null (already null)

        // 10. Build and return MissionEvent
        MissionEvent event = new MissionEvent();
        event.setId(UUID.randomUUID().toString());
        event.setMissionId(missionId);
        event.setTurnNumber(turnNumber);
        event.setEventId(selectedEventId);
        event.setEventName(def.name());
        event.setSeverity(severity);
        event.setDescription(def.description());
        event.setResolved(false);
        event.setBlackout("solar_storm".equals(selectedEventId));
        event.setResolvedBy(null);
        event.setAffectedCrewId(affectedCrewId);
        event.setOccurredAt(Instant.now());
        event.setDeadlineAt(deadlineAt);

        return event;
    }

    /**
     * Calculate resource/health modifiers from a list of active (unresolved) events.
     * Exact port of eventEngine.ts calculateEventModifiers.
     */
    public EventModifiers calculateEventModifiers(List<MissionEvent> activeEvents) {
        double oxygenMod = 1.0;
        double powerMod  = 1.0;
        double crewHealthPenaltyPerTurn = 0.0;

        for (MissionEvent event : activeEvents) {
            switch (event.getEventId()) {
                case "equipment_fail" -> oxygenMod += 1.0;
                case "oxygen_leak"   -> oxygenMod += 0.15;
                case "meteor_shower" -> powerMod  += 0.1;
                case "power_surge"   -> powerMod  += 0.1;
                case "hull_breach"   -> crewHealthPenaltyPerTurn += 5.0;
                default -> { /* no modifier */ }
            }
        }

        return new EventModifiers(oxygenMod, powerMod, crewHealthPenaltyPerTurn);
    }

    /**
     * Return the order type that resolves the given event, or null for events
     * that have no resolving order (positive events, etc.).
     */
    public String getEventResolvingOrder(String eventId) {
        return switch (eventId) {
            case "equipment_fail" -> "repair";
            case "meteor_shower"  -> "repair";
            case "oxygen_leak"    -> "repair";
            case "hull_breach"    -> "repair";
            case "nav_error"      -> "nav_correct";
            case "psych_crisis"   -> "boost_morale";
            case "psych_drift"    -> "boost_morale";
            case "medical"        -> "med_check";
            case "power_surge"    -> "power_save";
            default               -> null;
        };
    }

    /**
     * Return the crewId best suited to autonomously handle the given event.
     * Falls back to first available crew member, or "cmd".
     */
    public String getAutonomyCrewForEvent(String eventId, List<String> crewIds) {
        String preferred = switch (eventId) {
            case "medical"        -> "med";
            case "equipment_fail" -> "eng";
            case "oxygen_leak"    -> "eng";
            case "hull_breach"    -> "eng";
            case "power_surge"    -> "eng";
            case "nav_error"      -> "plt";
            case "psych_crisis"   -> "med";
            case "psych_drift"    -> "med";
            case "meteor_shower"  -> "eng";
            case "solar_storm"    -> "cmd";
            default               -> null;
        };

        if (preferred != null && crewIds != null && crewIds.contains(preferred)) {
            return preferred;
        }
        if (crewIds == null || crewIds.isEmpty()) {
            return "cmd";
        }
        return crewIds.get(0);
    }
}
