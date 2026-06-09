package com.groundcontrol.service;

import com.groundcontrol.config.BadRequestException;
import com.groundcontrol.constants.CrewDefinition;
import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.constants.PhaseDef;
import com.groundcontrol.constants.ResourceDefinition;
import com.groundcontrol.model.*;
import com.groundcontrol.repository.*;
import com.groundcontrol.service.AutonomyEngineService.AutonomyResult;
import com.groundcontrol.service.EventEngineService.EventModifiers;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GameEngineService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GameEngineService.class);

    // Prevents concurrent ticks for the same mission (mirrors Node single-thread safety)
    private static final Set<String> tickingNow = ConcurrentHashMap.newKeySet();

    private final MissionRepository missionRepo;
    private final CrewRepository crewRepo;
    private final ResourceRepository resourceRepo;
    private final EventRepository eventRepo;
    private final OrderRepository orderRepo;
    private final CommsRepository commsRepo;
    private final ChecklistRepository checklistRepo;
    private final EventEngineService eventEngine;
    private final AutonomyEngineService autonomyEngine;
    private final OpenAiService openAiService;

    public GameEngineService(
            MissionRepository missionRepo,
            CrewRepository crewRepo,
            ResourceRepository resourceRepo,
            EventRepository eventRepo,
            OrderRepository orderRepo,
            CommsRepository commsRepo,
            ChecklistRepository checklistRepo,
            EventEngineService eventEngine,
            AutonomyEngineService autonomyEngine,
            OpenAiService openAiService) {
        this.missionRepo = missionRepo;
        this.crewRepo = crewRepo;
        this.resourceRepo = resourceRepo;
        this.eventRepo = eventRepo;
        this.orderRepo = orderRepo;
        this.commsRepo = commsRepo;
        this.checklistRepo = checklistRepo;
        this.eventEngine = eventEngine;
        this.autonomyEngine = autonomyEngine;
        this.openAiService = openAiService;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DTOs (used by controllers in Task 9)
    // ─────────────────────────────────────────────────────────────────────────

    public static class MissionDto {
        public String id;
        public String playerName;
        public String missionName;
        public int currentTurn;
        public int currentSol;
        public int missionDay;
        public int phase;
        public String phaseName;
        public double distanceKm;
        public double score;
        public boolean inBlackout;
        public Integer blackoutEndsAtTurn;
        public String status;
        public int commDelay;
        public double signalMinutes;
        public Instant startedAt;
        public Instant updatedAt;
    }

    public static class CrewWithExtras {
        public String id;
        public String missionId;
        public String crewId;
        public String crewName;
        public String role;
        public double health;
        public double morale;
        public double fatigue;
        public String status;
        public String currentTaskId;
        public String currentOrderId;
        public Integer taskEndsAtTurn;
        public Instant updatedAt;
        public String emoji;
        public String personality;
    }

    public static class OrderWithTurns {
        public String id;
        public String missionId;
        public String orderType;
        public String orderName;
        public String targetCrewId;
        public int executesAtTurn;
        public String status;
        public String resultText;
        public Instant sentAt;
        public Instant executedAt;
        public int turnsUntilExecution;
        public int durationTurns;
    }

    public static class GameState {
        public MissionDto mission;
        public List<CrewWithExtras> crew;
        public List<ShipResource> resources;
        public List<MissionEvent> activeEvents;
        public List<OrderWithTurns> pendingOrders;
        public List<CommMessage> comms;
        public List<ChecklistItem> checklists;
        public int unreadCommsCount;
        public boolean gameOver;
        public String gameOverReason;
        /** JWT do jogador, preenchido só na criação da missão (/game/start). */
        public String token;
    }

    private static class OrderEffectResult {
        final List<CrewMember> crew;
        final List<ShipResource> resources;
        final double score;
        final String resultText;
        final boolean success;

        OrderEffectResult(List<CrewMember> crew, List<ShipResource> resources,
                          double score, String resultText, boolean success) {
            this.crew = crew;
            this.resources = resources;
            this.score = score;
            this.resultText = resultText;
            this.success = success;
        }
    }

    private record GameOverResult(boolean isGameOver, String gameOverReason, boolean victory) {}

    private static class UpdateAvailableResult {
        final List<CrewMember> crew;
        final int affected;
        final int skipped;

        UpdateAvailableResult(List<CrewMember> crew, int affected, int skipped) {
            this.crew = crew;
            this.affected = affected;
            this.skipped = skipped;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getFullState
    // ─────────────────────────────────────────────────────────────────────────

    public GameState getFullState(String missionId) {
        Mission mission = missionRepo.findById(missionId);

        List<CrewMember> crew = crewRepo.findByMissionId(missionId);
        List<ShipResource> resources = resourceRepo.findByMissionId(missionId);
        List<MissionEvent> activeEvents = eventRepo.findUnresolvedByMissionId(missionId);
        List<Order> pendingOrders = orderRepo.findByMissionIdAndStatusIn(missionId, List.of("pending", "executing"));
        List<CommMessage> arrivedComms = commsRepo.findByMissionIdAndArrivedByTurn(missionId, mission.getCurrentTurn());

        List<ChecklistItem> allChecklists = checklistRepo.findByMissionId(missionId);
        int maxSolInDb = allChecklists.stream().mapToInt(ChecklistItem::getSol).max().orElse(0);
        int latestSol = Math.max(maxSolInDb, mission.getCurrentSol());
        final int finalLatestSol = latestSol;
        List<ChecklistItem> checklists = allChecklists.stream()
                .filter(item -> item.getSol() == finalLatestSol || !item.isCompleted())
                .sorted(Comparator.comparingInt(ChecklistItem::getSol).reversed()
                        .thenComparingInt(c -> c.isCompleted() ? 1 : 0))
                .limit(6)
                .collect(Collectors.toList());

        int unreadCommsCount = (int) arrivedComms.stream().filter(c -> !c.isRead()).count();

        PhaseDef phaseDef = GameConstants.getPhaseDef(mission.getPhase());
        double signalMinutes = GameConstants.getSignalMinutes(mission.getDistanceKm());

        Map<String, CrewDefinition> crewDefMap = buildCrewDefMap();

        List<CrewWithExtras> crewOut = crew.stream().map(c -> {
            CrewDefinition def = crewDefMap.get(c.getCrewId());
            return toCrewWithExtras(c, def != null ? def.emoji() : "👨‍🚀", def != null ? def.personality() : "");
        }).collect(Collectors.toList());

        List<OrderWithTurns> ordersOut = pendingOrders.stream()
                .map(o -> toOrderWithTurns(o, mission.getCurrentTurn()))
                .collect(Collectors.toList());

        arrivedComms.sort(Comparator.comparingInt(CommMessage::getArrivesAtTurn));

        GameState state = new GameState();
        state.mission = toMissionDto(mission, phaseDef, signalMinutes);
        state.crew = crewOut;
        state.resources = resources;
        state.activeEvents = activeEvents;
        state.pendingOrders = ordersOut;
        state.comms = arrivedComms;
        state.checklists = checklists;
        state.unreadCommsCount = unreadCommsCount;
        state.gameOver = "game_over".equals(mission.getStatus());
        if (state.gameOver) {
            GameOverResult gor = evaluateGameOver(crew, resources, mission.getCurrentSol());
            state.gameOverReason = !gor.gameOverReason().isEmpty() ? gor.gameOverReason() : "Missão encerrada.";
        } else {
            state.gameOverReason = null;
        }
        return state;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // startMission
    // ─────────────────────────────────────────────────────────────────────────

    public GameState startMission(String playerName) {
        String missionId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        Mission mission = new Mission();
        mission.setId(missionId);
        mission.setPlayerName(playerName);
        mission.setMissionName("Ares I");
        mission.setCurrentTurn(0);
        mission.setCurrentSol(0);
        mission.setMissionDay(0);
        mission.setPhase(1);
        mission.setDistanceKm(0);
        mission.setScore(0);
        mission.setInBlackout(false);
        mission.setBlackoutEndsAtTurn(null);
        mission.setStatus("active");
        mission.setStartedAt(now);
        mission.setUpdatedAt(now);
        missionRepo.insert(mission);

        generateWeeklyChecklist(missionId, 0);

        List<CrewMember> crewList = new ArrayList<>();
        for (CrewDefinition def : GameConstants.CREW) {
            CrewMember member = new CrewMember();
            member.setId(UUID.randomUUID().toString());
            member.setMissionId(missionId);
            member.setCrewId(def.crewId());
            member.setCrewName(def.name());
            member.setRole(def.role());
            member.setHealth(100);
            member.setMorale(85);
            member.setFatigue(20);
            member.setStatus("nominal");
            member.setCurrentTaskId(null);
            member.setCurrentOrderId(null);
            member.setTaskEndsAtTurn(null);
            member.setUpdatedAt(now);
            crewList.add(member);
        }
        crewRepo.insertAll(crewList);

        List<ShipResource> resourceList = new ArrayList<>();
        for (ResourceDefinition def : GameConstants.RESOURCES) {
            ShipResource res = new ShipResource();
            res.setId(UUID.randomUUID().toString());
            res.setMissionId(missionId);
            res.setResourceKey(def.key());
            res.setCurrentValue(def.initialValue());
            res.setMaxValue(def.maxValue());
            res.setUpdatedAt(now);
            resourceList.add(res);
        }
        resourceRepo.insertAll(resourceList);

        String welcomeText =
                "Dia 0 — Missão ARES I confirmada em trânsito.\n\n" +
                "Diretor " + playerName + ", bem-vindo ao posto de comando — a Cmdt. Ribeiro confirmou " +
                "separação nominal da plataforma de lançamento e a tripulação está operacional.\n\n" +
                "A partir deste momento, toda comunicação com a nave está sujeita a atraso de sinal: " +
                "as ordens que você transmitir chegarão à tripulação em 1 ou mais ticks, e as respostas " +
                "deles levarão o mesmo tempo para retornar.\n\n" +
                "A missão avança automaticamente — não há botão de pausa; o espaço não espera. " +
                "Monitore recursos, responda a eventos e transmita ordens com antecedência: quando o alerta " +
                "aparecer no painel, o tempo para agir já está contado.\n\n" +
                "JPL fora — a missão é sua, Diretor.";

        CommMessage welcome = buildComm(missionId, 0,
                "CONTROLE DE MISSÃO JPL", "Controle de Missão",
                welcomeText, false, true, 0);
        commsRepo.insert(welcome);

        return getFullState(missionId);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // tickMission
    // ─────────────────────────────────────────────────────────────────────────

    public GameState tickMission(String missionId) {
        log.debug("[GameEngine] Iniciando tick para missão: {}", missionId);
        if (!tickingNow.add(missionId)) {
            return getFullState(missionId);
        }
        try {
            return doTick(missionId);
        } finally {
            tickingNow.remove(missionId);
        }
    }

    private GameState doTick(String missionId) {
        Mission mission = missionRepo.findById(missionId);
        if ("game_over".equals(mission.getStatus())) {
            throw new BadRequestException("Missão encerrada");
        }

        List<CrewMember> crew = crewRepo.findByMissionId(missionId);
        List<ShipResource> resources = resourceRepo.findByMissionId(missionId);
        List<MissionEvent> activeEvents = eventRepo.findUnresolvedByMissionId(missionId);

        int newTurn = mission.getCurrentTurn() + 1;
        double missionScore = mission.getScore() + 10;
        int newSol = newTurn;
        int newMissionDay = newSol;

        if (newSol > mission.getCurrentSol() && newSol % 7 == 0) {
            generateWeeklyChecklist(missionId, newSol);
        }

        int newPhase = GameConstants.phaseFromDay(newMissionDay);
        double newDistance = GameConstants.calculateDistance(newMissionDay);
        PhaseDef phaseDef = GameConstants.getPhaseDef(newPhase);
        int commDelay = phaseDef.commDelay();
        double psychModifier = phaseDef.psychModifier();

        EventModifiers eventMods = eventEngine.calculateEventModifiers(activeEvents);
        resources = applyResourceConsumption(resources, eventMods.oxygenMod(), eventMods.powerMod());
        double crewHealthPenaltyPerTurn = eventMods.crewHealthPenaltyPerTurn();

        // ── Blackout path ─────────────────────────────────────────────────────
        if (mission.isInBlackout()) {
            crew = applyBlackoutCrewEffects(crew, crewHealthPenaltyPerTurn);
            boolean blackoutEnded = mission.getBlackoutEndsAtTurn() != null
                    && newTurn >= mission.getBlackoutEndsAtTurn();

            GameOverResult gor = evaluateGameOver(crew, resources, newSol);
            persistCrewAndResources(crew, resources);

            Mission upd = copyMission(mission);
            upd.setCurrentTurn(newTurn);
            upd.setCurrentSol(newSol);
            upd.setMissionDay(newMissionDay);
            upd.setPhase(newPhase);
            upd.setDistanceKm(newDistance);
            upd.setScore(missionScore);
            upd.setInBlackout(!gor.isGameOver() && !blackoutEnded);
            upd.setStatus(gor.isGameOver() ? "game_over" : "active");
            upd.setUpdatedAt(Instant.now());
            missionRepo.update(upd);

            if (blackoutEnded && !gor.isGameOver()) {
                int burstCount = 3 + new Random().nextInt(2);
                List<CrewMember> shuffled = new ArrayList<>(crew);
                Collections.shuffle(shuffled);
                Map<String, CrewDefinition> crewDefMap = buildCrewDefMap();
                Mission updatedMission = upd;
                for (CrewMember member : shuffled.subList(0, Math.min(burstCount, shuffled.size()))) {
                    CrewDefinition crewDef = crewDefMap.get(member.getCrewId());
                    if (crewDef == null) continue;
                    try {
                        String msg = openAiService.generateBlackoutBurstMessage(
                                member, crewDef.personality(), updatedMission,
                                GameConstants.BLACKOUT_DURATION_TURNS);
                        commsRepo.insert(buildComm(missionId, newTurn, crewDef.name(), crewDef.role(),
                                msg, true, false, newTurn));
                    } catch (Exception ignored) {}
                }
                eventRepo.markResolvedBySolarStorm(missionId);
            }

            GameState state = getFullState(missionId);
            if (gor.isGameOver()) {
                state.gameOver = true;
                state.gameOverReason = gor.gameOverReason();
            }
            return state;
        }

        // ── Expired event penalties ───────────────────────────────────────────
        List<MissionEvent> expiredEvents = eventRepo.findExpired(missionId);
        for (MissionEvent expired : expiredEvents) {
            OrderEffectResult pen = applyExpiredEventPenalty(
                    expired.getEventId(), crew, resources, missionScore, expired.getAffectedCrewId());
            crew = pen.crew;
            resources = pen.resources;
            missionScore = pen.score;
            eventRepo.markResolved(expired.getId(), "expired");
        }
        if (!expiredEvents.isEmpty()) {
            Set<String> expiredIds = expiredEvents.stream().map(MissionEvent::getId).collect(Collectors.toSet());
            activeEvents = activeEvents.stream()
                    .filter(e -> !expiredIds.contains(e.getId()))
                    .collect(Collectors.toList());
        }

        // ── Mood decay params ─────────────────────────────────────────────────
        double extraMoodDecay = newMissionDay > 90 ? 0.2 : newMissionDay > 60 ? 0.1 : 0;
        double moodDecayPerTurn = 0.12 * psychModifier + extraMoodDecay;

        // ── Task completion ───────────────────────────────────────────────────
        for (int i = 0; i < crew.size(); i++) {
            CrewMember member = crew.get(i);
            if (member.getCurrentTaskId() == null
                    || member.getTaskEndsAtTurn() == null
                    || newTurn < member.getTaskEndsAtTurn()) continue;

            String taskId = member.getCurrentTaskId();
            log.debug("[GameEngine] Tripulante {} completou tarefa: {}", member.getCrewId(), taskId);

            Order fakeOrder = new Order();
            fakeOrder.setOrderType(taskId);
            fakeOrder.setTargetCrewId(member.getCrewId());

            OrderEffectResult res = applyOrderEffect(fakeOrder, crew, resources, missionScore, activeEvents);
            crew = new ArrayList<>(res.crew);
            resources = res.resources;
            missionScore = res.score;

            String currentOrderId = member.getCurrentOrderId();
            CrewMember cleared = copyCrewMember(crew.get(i));
            cleared.setCurrentTaskId(null);
            cleared.setCurrentOrderId(null);
            cleared.setTaskEndsAtTurn(null);
            crew.set(i, cleared);

            Order executingOrder = null;
            if (currentOrderId != null) {
                Order found = orderRepo.findById(currentOrderId);
                if (found != null && "executing".equals(found.getStatus())) executingOrder = found;
            }
            if (executingOrder == null) {
                executingOrder = orderRepo.findExecutingByCrewIdAndType(missionId, member.getCrewId(), taskId);
            }

            String targetEventId = executingOrder != null ? executingOrder.getTargetEventId() : null;
            String targetChecklistId = executingOrder != null ? executingOrder.getTargetChecklistId() : null;

            MissionEvent resolvable = findResolvableEvent(activeEvents, targetEventId, taskId);
            if (res.success && resolvable != null) {
                eventRepo.markResolved(resolvable.getId(), taskId);
                missionScore += 50;
            }

            CrewDefinition crewDef = GameConstants.getCrewDef(member.getCrewId());
            if (crewDef != null) {
                commsRepo.insert(buildComm(missionId, newTurn, crewDef.name(), crewDef.role(),
                        "Tarefa concluída: " + taskId + ". " + res.resultText,
                        true, false, newTurn));
            }

            if (res.success) {
                if (targetChecklistId != null) {
                    checklistRepo.markCompletedById(targetChecklistId, missionId, member.getCrewId());
                } else {
                    checklistRepo.markCompletedByTaskIdCurrentSol(missionId, taskId, member.getCrewId());
                }
            }

            if (executingOrder != null) {
                executingOrder.setStatus(res.success ? "completed" : "failed");
                executingOrder.setResultText(res.resultText);
                executingOrder.setExecutedAt(Instant.now());
                orderRepo.update(executingOrder);
            }
        }

        // ── Nav error fuel drain ──────────────────────────────────────────────
        boolean hasNavError = activeEvents.stream()
                .anyMatch(e -> "nav_error".equals(e.getEventId()) && !e.isResolved());
        if (hasNavError) {
            resources = updateResource(resources, "fuel", -0.5);
        }

        // ── Execute pending orders ────────────────────────────────────────────
        List<Order> pendingToExecute = orderRepo.findPendingReadyToExecute(missionId, newTurn);
        for (Order order : pendingToExecute) {
            if (order.getTargetCrewId() != null) {
                int idx = findCrewIndexByCrewId(crew, order.getTargetCrewId());
                if (idx == -1) {
                    order.setStatus("failed");
                    order.setResultText("FALHA: Tripulante alvo não encontrado na missão.");
                    order.setExecutedAt(Instant.now());
                    orderRepo.update(order);
                } else {
                    CrewMember target = crew.get(idx);
                    if (target.getCurrentTaskId() != null) {
                        order.setStatus("failed");
                        order.setResultText("FALHA: Tripulante ocupado com " + target.getCurrentTaskId());
                        order.setExecutedAt(Instant.now());
                        orderRepo.update(order);
                        CrewDefinition cd = GameConstants.getCrewDef(order.getTargetCrewId());
                        if (cd != null) {
                            commsRepo.insert(buildComm(missionId, newTurn, cd.name(), cd.role(),
                                    "Não posso realizar " + order.getOrderName() + " agora, estou ocupado!",
                                    true, false, newTurn));
                        }
                    } else {
                        CrewMember assigned = copyCrewMember(target);
                        assigned.setCurrentTaskId(order.getOrderType());
                        assigned.setCurrentOrderId(order.getId());
                        assigned.setTaskEndsAtTurn(newTurn + order.getDurationTurns());
                        crew.set(idx, assigned);

                        order.setStatus("executing");
                        order.setResultText("Em execução: " + order.getOrderName());
                        orderRepo.update(order);

                        if (order.getTargetChecklistId() != null) {
                            checklistRepo.assignCrewById(order.getTargetChecklistId(), missionId, order.getTargetCrewId());
                        } else {
                            checklistRepo.assignCrewByTaskIdCurrentSol(missionId, order.getOrderType(), order.getTargetCrewId());
                        }

                        CrewDefinition cd = GameConstants.getCrewDef(order.getTargetCrewId());
                        if (cd != null) {
                            commsRepo.insert(buildComm(missionId, newTurn, cd.name(), cd.role(),
                                    "Entendido, Controle. Iniciando " + order.getOrderName() + ".",
                                    true, false, newTurn));
                        }
                    }
                }
            } else {
                OrderEffectResult res = applyOrderEffect(order, crew, resources, missionScore, activeEvents);
                crew = res.crew;
                resources = res.resources;
                missionScore = res.score;

                order.setStatus(res.success ? "completed" : "failed");
                order.setResultText(res.resultText);
                order.setExecutedAt(Instant.now());
                orderRepo.update(order);

                MissionEvent resolvable = findResolvableEvent(activeEvents, order.getTargetEventId(), order.getOrderType());
                if (res.success && resolvable != null) {
                    eventRepo.markResolved(resolvable.getId(), order.getOrderType());
                    missionScore += 50;
                }

                if (res.success) {
                    if (order.getTargetChecklistId() != null) {
                        checklistRepo.markCompletedById(order.getTargetChecklistId(), missionId, null);
                    } else {
                        checklistRepo.markCompletedByTaskIdCurrentSol(missionId, order.getOrderType(), null);
                    }
                }
            }
        }

        // ── Crew stat decay ───────────────────────────────────────────────────
        double oxygenVal = getResourceValue(resources, "oxygen");
        double foodVal   = getResourceValue(resources, "food");
        double waterVal  = getResourceValue(resources, "water");

        List<CrewMember> decayedCrew = new ArrayList<>();
        for (CrewMember c : crew) {
            double health = c.getHealth() - crewHealthPenaltyPerTurn - 0.4;
            double morale = c.getMorale() - moodDecayPerTurn;
            double fatigue = c.getFatigue() + 3;

            if (c.getCurrentTaskId() != null) {
                fatigue += getActiveTaskFatiguePerTurn(c.getCurrentTaskId());
                morale -= 0.05;
            }

            if (oxygenVal < 10)      health -= 5;
            else if (oxygenVal < 25) health -= 1;
            if (foodVal < 10)        health -= 2;
            if (waterVal < 10)       health -= 3;

            final String cId = c.getCrewId();
            boolean hasMedEvent = activeEvents.stream()
                    .anyMatch(e -> "medical".equals(e.getEventId()) && !e.isResolved()
                            && cId.equals(e.getAffectedCrewId()));
            if (hasMedEvent) health -= 12;

            boolean hasPsychEvent = activeEvents.stream()
                    .anyMatch(e -> ("psych_crisis".equals(e.getEventId()) || "psych_drift".equals(e.getEventId()))
                            && !e.isResolved());
            if (hasPsychEvent) morale -= 2;

            health  = clamp(health,  0, 100);
            morale  = clamp(morale,  0, 100);
            fatigue = clamp(fatigue, 0, 100);

            CrewMember d = copyCrewMember(c);
            d.setHealth(health);
            d.setMorale(morale);
            d.setFatigue(fatigue);
            d.setStatus(GameConstants.calculateCrewStatus(health, morale, fatigue));
            decayedCrew.add(d);
        }
        crew = decayedCrew;

        // ── Autonomy check ────────────────────────────────────────────────────
        AutonomyResult autonomy = autonomyEngine.checkAndApplyAutonomy(
                missionId, newTurn, missionScore, false, newDistance, crew, resources);
        if (autonomy.fired) {
            missionScore = Math.max(0, missionScore + autonomy.scoreDelta);
            for (Map.Entry<String, Double> entry : autonomy.resourceDeltas.entrySet()) {
                resources = updateResourceClamped(resources, entry.getKey(), entry.getValue());
            }
            for (AutonomyResult.CrewDelta delta : autonomy.crewDeltas) {
                List<CrewMember> autoCrew = new ArrayList<>();
                for (CrewMember c : crew) {
                    if ("__all__".equals(delta.crewId) || c.getCrewId().equals(delta.crewId)) {
                        CrewMember u = copyCrewMember(c);
                        u.setHealth(clamp(c.getHealth() + delta.healthDelta, 0, 100));
                        u.setMorale(clamp(c.getMorale() + delta.moraleDelta, 0, 100));
                        autoCrew.add(u);
                    } else {
                        autoCrew.add(c);
                    }
                }
                crew = autoCrew;
            }
        }

        // ── Re-read active events (resolved events may have changed) ──────────
        List<MissionEvent> freshActiveEvents = eventRepo.findUnresolvedByMissionId(missionId);

        // ── Event trigger ─────────────────────────────────────────────────────
        boolean setBlackout = false;
        Integer blackoutEndsAt = null;
        List<String> unresolvedIds = freshActiveEvents.stream()
                .map(MissionEvent::getEventId).collect(Collectors.toList());

        if (Math.random() < GameConstants.EVENT_TRIGGER_CHANCE
                && freshActiveEvents.size() < GameConstants.MAX_ACTIVE_EVENTS) {
            List<String> crewIds = crew.stream().map(CrewMember::getCrewId).collect(Collectors.toList());
            MissionEvent newEvent = eventEngine.triggerRandomEvent(missionId, newTurn, newPhase, unresolvedIds, crewIds);
            if (newEvent != null) {
                eventRepo.insert(newEvent);

                if ("solar_storm".equals(newEvent.getEventId())) {
                    setBlackout = true;
                    blackoutEndsAt = newTurn + GameConstants.BLACKOUT_DURATION_TURNS;
                }

                if ("positive".equals(newEvent.getSeverity())) {
                    if ("good_news".equals(newEvent.getEventId())) {
                        missionScore += 25;
                        crew = mapAllCrew(crew, c -> {
                            CrewMember u = copyCrewMember(c);
                            u.setMorale(Math.min(100, c.getMorale() + 15));
                            return u;
                        });
                    } else if ("earth_message".equals(newEvent.getEventId())) {
                        crew = mapAllCrew(crew, c -> {
                            CrewMember u = copyCrewMember(c);
                            u.setMorale(Math.min(100, c.getMorale() + 10));
                            return u;
                        });
                    }
                    eventRepo.markResolved(newEvent.getId(), "auto");
                } else if ("high".equals(newEvent.getSeverity()) || "critical".equals(newEvent.getSeverity())) {
                    try {
                        double signalMins = GameConstants.getSignalMinutes(newDistance);
                        String advisorMsg = openAiService.generateProactiveAdvisorMessage(
                                newEvent, mission, signalMins);
                        commsRepo.insert(buildComm(missionId, newTurn,
                                "JPL ADVISOR", "Technical Advisor",
                                advisorMsg, false, false, newTurn));
                    } catch (Exception ignored) {}
                }
            }
        }

        // ── Final status recalc ───────────────────────────────────────────────
        crew = recalcStatus(crew);

        GameOverResult gor = evaluateGameOver(crew, resources, newSol);

        persistCrewAndResources(crew, resources);

        Mission upd = copyMission(mission);
        upd.setCurrentTurn(newTurn);
        upd.setCurrentSol(newSol);
        upd.setMissionDay(newMissionDay);
        upd.setPhase(newPhase);
        upd.setDistanceKm(newDistance);
        upd.setScore(missionScore);
        upd.setInBlackout(setBlackout);
        upd.setBlackoutEndsAtTurn(blackoutEndsAt);
        upd.setStatus(gor.isGameOver() ? "game_over" : "active");
        upd.setUpdatedAt(Instant.now());
        missionRepo.update(upd);

        // ── Crew message ──────────────────────────────────────────────────────
        if (!gor.isGameOver()) {
            double msgChance = !freshActiveEvents.isEmpty()
                    ? GameConstants.CREW_MSG_CHANCE_WITH_EVENTS
                    : GameConstants.CREW_MSG_CHANCE_NO_EVENTS;
            if (Math.random() < msgChance && !crew.isEmpty()) {
                CrewMember rndCrew = crew.get(new Random().nextInt(crew.size()));
                CrewDefinition crewDef = GameConstants.getCrewDef(rndCrew.getCrewId());
                if (crewDef != null) {
                    try {
                        String msg = openAiService.generateCrewMessage(
                                rndCrew, crewDef.emoji(), crewDef.personality(),
                                mission, GameConstants.getSignalMinutes(newDistance), freshActiveEvents);
                        commsRepo.insert(buildComm(missionId, newTurn,
                                crewDef.name(), crewDef.role(),
                                msg, true, false, newTurn + commDelay));
                    } catch (Exception ignored) {}
                }
            }
        }

        GameState state = getFullState(missionId);
        if (gor.isGameOver()) {
            state.gameOver = true;
            state.gameOverReason = gor.gameOverReason();
        }
        return state;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // applyOrderEffect — 16 order types, mirrors applyOrderEffect in gameEngine.ts
    // ─────────────────────────────────────────────────────────────────────────

    public OrderEffectResult applyOrderEffect(
            Order order, List<CrewMember> crew, List<ShipResource> resources,
            double score, List<MissionEvent> activeEvents) {

        List<CrewMember> c = new ArrayList<>(crew);
        List<ShipResource> r = new ArrayList<>(resources);
        double s = score;
        String resultText = "Ordem executada com sucesso.";
        boolean success = true;

        switch (order.getOrderType()) {
            case "ration":
                r = updateResource(r, "food", 8);
                r = updateResource(r, "water", 6);
                resultText = "Racionamento ajustado. Consumo de alimentos e água reduzido. Reservas aumentadas.";
                break;
            case "repair": {
                double spareParts = getResourceValue(r, "spare_parts");
                if (spareParts >= 2) {
                    r = updateResource(r, "spare_parts", -2);
                    r = updateResource(r, "power", 10);
                    r = updateResource(r, "oxygen", 5);
                    resultText = "Sistema reparado com sucesso. Peças sobressalentes utilizadas.";
                } else {
                    success = false;
                    resultText = "FALHA: Peças sobressalentes insuficientes para o reparo (necessário: 2).";
                }
                break;
            }
            case "rest": {
                UpdateAvailableResult upd = updateAvailableCrew(c, "fatigue", -30);
                c = upd.crew;
                success = upd.affected > 0;
                resultText = success
                        ? "Descanso obrigatório iniciado. " + upd.affected + " tripulante(s) livre(s) reduziram fadiga; " + upd.skipped + " em tarefa não descansaram."
                        : "FALHA: Todos os tripulantes estão ocupados. Descanso não aplicado.";
                break;
            }
            case "exercise": {
                UpdateAvailableResult upd = updateAvailableCrew(c, "health", 5);
                c = upd.crew;
                success = upd.affected > 0;
                resultText = success
                        ? "Protocolo de exercícios concluído. " + upd.affected + " tripulante(s) livre(s) melhoraram saúde; " + upd.skipped + " em tarefa ficaram de fora."
                        : "FALHA: Todos os tripulantes estão ocupados. Exercício não aplicado.";
                break;
            }
            case "med_check": {
                double medkits = getResourceValue(r, "medkits");
                if (medkits < 1) {
                    success = false;
                    resultText = "FALHA: Medkits insuficientes para avaliação médica.";
                } else if (order.getTargetCrewId() != null) {
                    c = updateTargetCrew(c, order.getTargetCrewId(), "health", 25);
                    r = updateResource(r, "medkits", -1);
                    resultText = "Avaliação médica concluída. Tripulante tratado pela Dra. Osei. Kit médico utilizado.";
                } else {
                    UpdateAvailableResult hp = updateAvailableCrew(c, "health", 10);
                    c = hp.crew;
                    UpdateAvailableResult mo = updateAvailableCrew(c, "morale", 5);
                    c = mo.crew;
                    r = updateResource(r, "medkits", -1);
                    success = hp.affected > 0;
                    resultText = success
                            ? "Avaliação médica geral concluída. " + hp.affected + " tripulante(s) livre(s) melhoraram saúde; " + hp.skipped + " em tarefa não compareceram."
                            : "FALHA: Todos os tripulantes estão ocupados. Avaliação médica não realizada.";
                }
                break;
            }
            case "power_save":
                r = updateResource(r, "power", 20);
                resultText = "Conservação de energia ativada. Consumo de energia reduzido temporariamente.";
                break;
            case "boost_morale": {
                UpdateAvailableResult mo = updateAvailableCrew(c, "morale", 20);
                c = mo.crew;
                UpdateAvailableResult fa = updateAvailableCrew(c, "fatigue", -10);
                c = fa.crew;
                success = mo.affected > 0;
                resultText = success
                        ? "Sessão de bem-estar concluída. " + mo.affected + " tripulante(s) livre(s) tiveram moral elevada; " + mo.skipped + " em tarefa ficaram de fora."
                        : "FALHA: Todos os tripulantes estão ocupados. Protocolo de moral não aplicado.";
                break;
            }
            case "nav_correct":
                r = updateResource(r, "fuel", -5);
                resultText = "Correção de trajetória executada. Queima de combustível realizada. Rota corrigida.";
                break;
            case "science":
                s += 30;
                c = updateTargetCrew(c, order.getTargetCrewId(), "morale", 5);
                resultText = "Experimento científico concluído com sucesso. Dados valiosos coletados para a missão.";
                break;
            case "emergency": {
                UpdateAvailableResult em = updateAvailableCrew(c, "fatigue", -10);
                c = em.crew;
                if (em.affected > 0) r = updateResource(r, "power", 5);
                success = em.affected > 0;
                resultText = success
                        ? "Protocolo de emergência ativado. " + em.affected + " tripulante(s) livre(s) responderam; " + em.skipped + " em tarefa mantiveram suas atividades críticas."
                        : "FALHA: Todos os tripulantes estão ocupados. Protocolo de emergência não coordenado.";
                break;
            }
            case "diag_solar":
                r = updateResource(r, "power", 5);
                s += 10;
                resultText = "Diagnóstico de painéis solares concluído. Eficiência otimizada.";
                break;
            case "med_eval":
                c = updateTargetCrew(c, order.getTargetCrewId(), "health", 10);
                s += 10;
                resultText = "Avaliação médica de rotina concluída. Parâmetros vitais estáveis.";
                break;
            case "nav_burn":
                r = updateResource(r, "fuel", -1);
                s += 20;
                resultText = "Calibração de navegação concluída. Trajetória refinada.";
                break;
            case "life_supp":
                r = updateResource(r, "oxygen", 5);
                s += 15;
                resultText = "Verificação de suporte de vida concluída. Sistemas nominais.";
                break;
            case "science_exp":
                s += 40;
                c = updateTargetCrew(c, order.getTargetCrewId(), "morale", 10);
                resultText = "Experimento científico semanal concluído. Novos dados enviados para a Terra.";
                break;
            case "inventory_check":
                r = updateResource(r, "spare_parts", 2);
                r = updateResource(r, "medkits", 1);
                log.debug("[GameEngine] Efeito inventory_check aplicado. Peças e Medkits incrementados.");
                resultText = "Inventário reavaliado. Itens extraviados localizados e organizados (+2 Peças, +1 Medkit até o limite).";
                break;
            default:
                resultText = "Ordem processada.";
                break;
        }

        if (success && order.getTargetCrewId() != null) {
            double fatigueCost = getTaskCompletionFatigue(order.getOrderType());
            if (fatigueCost > 0) {
                c = updateTargetCrew(c, order.getTargetCrewId(), "fatigue", fatigueCost);
            }
        }

        c = recalcStatus(c);
        return new OrderEffectResult(c, r, s, resultText, success);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private: evaluateGameOver, generateWeeklyChecklist, persist
    // ─────────────────────────────────────────────────────────────────────────

    private GameOverResult evaluateGameOver(List<CrewMember> crew, List<ShipResource> resources, int currentSol) {
        boolean anyDead  = crew.stream().anyMatch(c -> c.getHealth() <= 0);
        boolean oxygenOut = getResourceValue(resources, "oxygen") <= 0;
        boolean foodOut   = getResourceValue(resources, "food")   <= 0;
        boolean waterOut  = getResourceValue(resources, "water")  <= 0;
        boolean failed    = anyDead || oxygenOut || (foodOut && waterOut);
        boolean victory   = !failed && currentSol >= GameConstants.MARS_ARRIVAL_SOL;
        boolean isGameOver = failed || victory;

        String reason = "";
        if (anyDead)                  reason = "Tripulante perdido. Missão crítica encerrada.";
        else if (oxygenOut)           reason = "Oxigênio esgotado. Tripulação perdida.";
        else if (foodOut && waterOut) reason = "Suprimentos críticos esgotados. Missão encerrada.";
        else if (victory)             reason = "VITÓRIA: ARES I alcançou a órbita de Marte. Missão histórica concluída.";

        return new GameOverResult(isGameOver, reason, victory);
    }

    public void generateWeeklyChecklist(String missionId, int sol) {
        List<Map.Entry<String, String>> tasks = new ArrayList<>(List.of(
                Map.entry("diag_solar",      "Diagnóstico de Painéis Solares"),
                Map.entry("med_eval",        "Avaliação Médica de Rotina"),
                Map.entry("nav_burn",        "Calibração de Navegação"),
                Map.entry("life_supp",       "Verificação de Suporte de Vida"),
                Map.entry("science_exp",     "Experimento Científico Semanal"),
                Map.entry("inventory_check", "Reavaliar Inventário de Peças"),
                Map.entry("ration",          "Ajustar Rações"),
                Map.entry("exercise",        "Protocolo de Exercícios"),
                Map.entry("rest",            "Descanso Obrigatório")
        ));
        Collections.shuffle(tasks);
        for (Map.Entry<String, String> t : tasks.subList(0, 3)) {
            ChecklistItem item = new ChecklistItem();
            item.setId(UUID.randomUUID().toString());
            item.setMissionId(missionId);
            item.setSol(sol);
            item.setTaskId(t.getKey());
            item.setTaskName(t.getValue());
            item.setCompleted(false);
            item.setAssignedCrewId(null);
            checklistRepo.insert(item);
        }
    }

    private void persistCrewAndResources(List<CrewMember> crew, List<ShipResource> resources) {
        for (CrewMember c : crew) crewRepo.update(c);
        for (ShipResource r : resources) resourceRepo.update(r);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private: expired event penalties
    // ─────────────────────────────────────────────────────────────────────────

    private OrderEffectResult applyExpiredEventPenalty(
            String eventId, List<CrewMember> crew, List<ShipResource> resources,
            double score, String affectedCrewId) {

        List<CrewMember> c = new ArrayList<>(crew);
        List<ShipResource> r = new ArrayList<>(resources);
        double s = score;

        switch (eventId) {
            case "oxygen_leak":    r = updateResource(r, "oxygen", -30); break;
            case "hull_breach":    c = mapAllCrew(c, cm -> { CrewMember n = copyCrewMember(cm); n.setHealth(Math.max(0, cm.getHealth() - 25)); return n; }); break;
            case "equipment_fail": r = updateResource(r, "oxygen", -20); break;
            case "medical":        c = mapCrewById(c, affectedCrewId, cm -> { CrewMember n = copyCrewMember(cm); n.setHealth(Math.max(0, cm.getHealth() - 30)); return n; }); break;
            case "nav_error":      r = updateResource(r, "fuel", -20); s = Math.max(0, s - 50); break;
            case "psych_crisis":   c = mapAllCrew(c, cm -> { CrewMember n = copyCrewMember(cm); n.setMorale(Math.max(0, cm.getMorale() - 30)); return n; }); break;
            case "psych_drift":    c = mapCrewById(c, affectedCrewId, cm -> { CrewMember n = copyCrewMember(cm); n.setMorale(Math.max(0, cm.getMorale() - 40)); return n; }); break;
            case "meteor_shower":  r = updateResource(r, "power", -20); break;
            case "power_surge":    r = updateResource(r, "power", -15); break;
        }

        c = recalcStatus(c);
        return new OrderEffectResult(c, r, s, "", true);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private: resource + crew helpers
    // ─────────────────────────────────────────────────────────────────────────

    private List<ShipResource> applyResourceConsumption(List<ShipResource> resources, double oxygenMod, double powerMod) {
        Map<String, Double> base = new HashMap<>();
        base.put("oxygen",      0.8);
        base.put("food",        0.5);
        base.put("water",       0.6);
        base.put("fuel",        0.2);
        base.put("power",       1.0);
        base.put("medkits",     0.0);
        base.put("spare_parts", 0.0);

        List<ShipResource> result = new ArrayList<>();
        for (ShipResource r : resources) {
            double rate = base.getOrDefault(r.getResourceKey(), 0.0);
            if ("oxygen".equals(r.getResourceKey())) rate *= oxygenMod;
            if ("power".equals(r.getResourceKey()))  rate *= powerMod;
            ShipResource u = copyResource(r);
            u.setCurrentValue(Math.max(0, r.getCurrentValue() - rate));
            result.add(u);
        }
        return result;
    }

    private List<ShipResource> updateResource(List<ShipResource> resources, String key, double delta) {
        List<ShipResource> result = new ArrayList<>();
        for (ShipResource r : resources) {
            if (key.equals(r.getResourceKey())) {
                ShipResource u = copyResource(r);
                double newVal = Math.max(0, Math.min(r.getMaxValue(), r.getCurrentValue() + delta));
                log.debug("[GameEngine] Atualizando {}: {} -> {} (delta: {}, max: {})",
                        key, r.getCurrentValue(), newVal, delta, r.getMaxValue());
                u.setCurrentValue(newVal);
                result.add(u);
            } else {
                result.add(r);
            }
        }
        return result;
    }

    private List<ShipResource> updateResourceClamped(List<ShipResource> resources, String key, double delta) {
        return updateResource(resources, key, delta);
    }

    private double getResourceValue(List<ShipResource> resources, String key) {
        return resources.stream()
                .filter(r -> key.equals(r.getResourceKey()))
                .mapToDouble(ShipResource::getCurrentValue)
                .findFirst()
                .orElse(100.0);
    }

    private List<CrewMember> applyBlackoutCrewEffects(List<CrewMember> crew, double crewHealthPenaltyPerTurn) {
        return crew.stream().map(c -> {
            double fatigueAdd = 4 + (c.getCurrentTaskId() != null
                    ? getActiveTaskFatiguePerTurn(c.getCurrentTaskId()) : 0);
            double health  = clamp(c.getHealth() - 1 - crewHealthPenaltyPerTurn, 0, 100);
            double morale  = clamp(c.getMorale() - 3, 0, 100);
            double fatigue = clamp(c.getFatigue() + fatigueAdd, 0, 100);
            CrewMember n = copyCrewMember(c);
            n.setHealth(health);
            n.setMorale(morale);
            n.setFatigue(fatigue);
            n.setStatus(GameConstants.calculateCrewStatus(health, morale, fatigue));
            return n;
        }).collect(Collectors.toList());
    }

    private UpdateAvailableResult updateAvailableCrew(List<CrewMember> crew, String field, double delta) {
        int affected = 0, skipped = 0;
        List<CrewMember> result = new ArrayList<>();
        for (CrewMember c : crew) {
            if (c.getCurrentTaskId() != null) {
                skipped++;
                result.add(c);
            } else {
                affected++;
                result.add(applyCrewFieldDelta(c, field, delta));
            }
        }
        return new UpdateAvailableResult(result, affected, skipped);
    }

    private List<CrewMember> updateTargetCrew(List<CrewMember> crew, String targetId, String field, double delta) {
        if (targetId == null) return crew;
        return crew.stream()
                .map(c -> targetId.equals(c.getCrewId()) ? applyCrewFieldDelta(c, field, delta) : c)
                .collect(Collectors.toList());
    }

    private List<CrewMember> mapAllCrew(List<CrewMember> crew, Function<CrewMember, CrewMember> fn) {
        return crew.stream().map(fn).collect(Collectors.toList());
    }

    private List<CrewMember> mapCrewById(List<CrewMember> crew, String crewId, Function<CrewMember, CrewMember> fn) {
        if (crewId == null) return crew;
        return crew.stream().map(c -> crewId.equals(c.getCrewId()) ? fn.apply(c) : c).collect(Collectors.toList());
    }

    private CrewMember applyCrewFieldDelta(CrewMember c, String field, double delta) {
        CrewMember n = copyCrewMember(c);
        switch (field) {
            case "health":  n.setHealth(clamp(c.getHealth() + delta,   0, 100)); break;
            case "morale":  n.setMorale(clamp(c.getMorale() + delta,   0, 100)); break;
            case "fatigue": n.setFatigue(clamp(c.getFatigue() + delta, 0, 100)); break;
        }
        return n;
    }

    private List<CrewMember> recalcStatus(List<CrewMember> crew) {
        return crew.stream().map(c -> {
            CrewMember n = copyCrewMember(c);
            n.setStatus(GameConstants.calculateCrewStatus(c.getHealth(), c.getMorale(), c.getFatigue()));
            return n;
        }).collect(Collectors.toList());
    }

    private double getActiveTaskFatiguePerTurn(String orderType) {
        Set<String> heavy = Set.of("repair", "inventory_check", "science", "science_exp", "life_supp");
        Set<String> light = Set.of("med_check", "med_eval", "nav_burn", "diag_solar");
        if (heavy.contains(orderType)) return 2.5;
        if (light.contains(orderType)) return 1.5;
        return 2.0;
    }

    private double getTaskCompletionFatigue(String orderType) {
        return switch (orderType) {
            case "repair"          -> 6.0;
            case "inventory_check" -> 8.0;
            case "science"         -> 5.0;
            case "science_exp"     -> 5.0;
            case "life_supp"       -> 4.0;
            case "med_check"       -> 2.0;
            case "med_eval"        -> 2.0;
            case "nav_burn"        -> 2.0;
            case "diag_solar"      -> 2.0;
            default                -> 0.0;
        };
    }

    private MissionEvent findResolvableEvent(List<MissionEvent> events, String targetEventId, String orderType) {
        if (targetEventId != null) {
            return events.stream()
                    .filter(e -> !e.isResolved() && e.getId().equals(targetEventId)
                            && orderType.equals(eventEngine.getEventResolvingOrder(e.getEventId())))
                    .findFirst().orElse(null);
        }
        return events.stream()
                .filter(e -> !e.isResolved()
                        && (orderType.equals(eventEngine.getEventResolvingOrder(e.getEventId()))
                                || "emergency".equals(orderType)))
                .findFirst().orElse(null);
    }

    private int findCrewIndexByCrewId(List<CrewMember> crew, String crewId) {
        for (int i = 0; i < crew.size(); i++) {
            if (crewId.equals(crew.get(i).getCrewId())) return i;
        }
        return -1;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private: copy helpers, builders, converters
    // ─────────────────────────────────────────────────────────────────────────

    private CommMessage buildComm(String missionId, int turnNumber, String sender, String senderRole,
                                  String message, boolean fromCrew, boolean autonomous, int arrivesAtTurn) {
        CommMessage m = new CommMessage();
        m.setId(UUID.randomUUID().toString());
        m.setMissionId(missionId);
        m.setTurnNumber(turnNumber);
        m.setSender(sender);
        m.setSenderRole(senderRole);
        m.setMessage(message);
        m.setFromCrew(fromCrew);
        m.setAutonomous(autonomous);
        m.setArrivesAtTurn(arrivesAtTurn);
        m.setRead(false);
        m.setSentAt(Instant.now());
        return m;
    }

    private CrewMember copyCrewMember(CrewMember src) {
        CrewMember n = new CrewMember();
        n.setId(src.getId());
        n.setMissionId(src.getMissionId());
        n.setCrewId(src.getCrewId());
        n.setCrewName(src.getCrewName());
        n.setRole(src.getRole());
        n.setHealth(src.getHealth());
        n.setMorale(src.getMorale());
        n.setFatigue(src.getFatigue());
        n.setStatus(src.getStatus());
        n.setCurrentTaskId(src.getCurrentTaskId());
        n.setCurrentOrderId(src.getCurrentOrderId());
        n.setTaskEndsAtTurn(src.getTaskEndsAtTurn());
        n.setUpdatedAt(src.getUpdatedAt());
        return n;
    }

    private ShipResource copyResource(ShipResource src) {
        ShipResource n = new ShipResource();
        n.setId(src.getId());
        n.setMissionId(src.getMissionId());
        n.setResourceKey(src.getResourceKey());
        n.setCurrentValue(src.getCurrentValue());
        n.setMaxValue(src.getMaxValue());
        n.setUpdatedAt(src.getUpdatedAt());
        return n;
    }

    private Mission copyMission(Mission src) {
        Mission n = new Mission();
        n.setId(src.getId());
        n.setPlayerName(src.getPlayerName());
        n.setMissionName(src.getMissionName());
        n.setCurrentTurn(src.getCurrentTurn());
        n.setCurrentSol(src.getCurrentSol());
        n.setMissionDay(src.getMissionDay());
        n.setPhase(src.getPhase());
        n.setDistanceKm(src.getDistanceKm());
        n.setScore(src.getScore());
        n.setInBlackout(src.isInBlackout());
        n.setBlackoutEndsAtTurn(src.getBlackoutEndsAtTurn());
        n.setStatus(src.getStatus());
        n.setStartedAt(src.getStartedAt());
        n.setUpdatedAt(src.getUpdatedAt());
        return n;
    }

    private MissionDto toMissionDto(Mission m, PhaseDef phaseDef, double signalMinutes) {
        MissionDto dto = new MissionDto();
        dto.id = m.getId();
        dto.playerName = m.getPlayerName();
        dto.missionName = m.getMissionName();
        dto.currentTurn = m.getCurrentTurn();
        dto.currentSol = m.getCurrentSol();
        dto.missionDay = m.getMissionDay();
        dto.phase = m.getPhase();
        dto.phaseName = phaseDef.name();
        dto.distanceKm = m.getDistanceKm();
        dto.score = m.getScore();
        dto.inBlackout = m.isInBlackout();
        dto.blackoutEndsAtTurn = m.getBlackoutEndsAtTurn();
        dto.status = m.getStatus();
        dto.commDelay = phaseDef.commDelay();
        dto.signalMinutes = signalMinutes;
        dto.startedAt = m.getStartedAt();
        dto.updatedAt = m.getUpdatedAt();
        return dto;
    }

    private CrewWithExtras toCrewWithExtras(CrewMember c, String emoji, String personality) {
        CrewWithExtras e = new CrewWithExtras();
        e.id = c.getId();
        e.missionId = c.getMissionId();
        e.crewId = c.getCrewId();
        e.crewName = c.getCrewName();
        e.role = c.getRole();
        e.health = c.getHealth();
        e.morale = c.getMorale();
        e.fatigue = c.getFatigue();
        e.status = c.getStatus();
        e.currentTaskId = c.getCurrentTaskId();
        e.currentOrderId = c.getCurrentOrderId();
        e.taskEndsAtTurn = c.getTaskEndsAtTurn();
        e.updatedAt = c.getUpdatedAt();
        e.emoji = emoji;
        e.personality = personality;
        return e;
    }

    private OrderWithTurns toOrderWithTurns(Order o, int currentTurn) {
        OrderWithTurns ot = new OrderWithTurns();
        ot.id = o.getId();
        ot.missionId = o.getMissionId();
        ot.orderType = o.getOrderType();
        ot.orderName = o.getOrderName();
        ot.targetCrewId = o.getTargetCrewId();
        ot.executesAtTurn = o.getExecutesAtTurn();
        ot.status = o.getStatus();
        ot.resultText = o.getResultText();
        ot.sentAt = o.getSentAt();
        ot.executedAt = o.getExecutedAt();
        ot.turnsUntilExecution = Math.max(0, o.getExecutesAtTurn() - currentTurn);
        ot.durationTurns = o.getDurationTurns();
        return ot;
    }

    private Map<String, CrewDefinition> buildCrewDefMap() {
        Map<String, CrewDefinition> map = new HashMap<>();
        for (CrewDefinition def : GameConstants.CREW) map.put(def.crewId(), def);
        return map;
    }

    private double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }
}
