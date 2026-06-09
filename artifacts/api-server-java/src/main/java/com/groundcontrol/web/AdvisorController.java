package com.groundcontrol.web;

import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.constants.PhaseDef;
import com.groundcontrol.model.*;
import com.groundcontrol.repository.*;
import com.groundcontrol.security.Authz;
import com.groundcontrol.service.OpenAiService;
import com.groundcontrol.service.OpenAiService.AdvisorAnalysis;
import com.groundcontrol.web.dto.AdvisorRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
public class AdvisorController {

    private static final Logger log = LoggerFactory.getLogger(AdvisorController.class);

    private final MissionRepository missionRepo;
    private final CrewRepository crewRepo;
    private final ResourceRepository resourceRepo;
    private final EventRepository eventRepo;
    private final ChecklistRepository checklistRepo;
    private final AdvisorLogRepository advisorLogRepo;
    private final OpenAiService openAiService;
    private final ObjectMapper objectMapper;

    public AdvisorController(
            MissionRepository missionRepo,
            CrewRepository crewRepo,
            ResourceRepository resourceRepo,
            EventRepository eventRepo,
            ChecklistRepository checklistRepo,
            AdvisorLogRepository advisorLogRepo,
            OpenAiService openAiService,
            ObjectMapper objectMapper) {
        this.missionRepo = missionRepo;
        this.crewRepo = crewRepo;
        this.resourceRepo = resourceRepo;
        this.eventRepo = eventRepo;
        this.checklistRepo = checklistRepo;
        this.advisorLogRepo = advisorLogRepo;
        this.openAiService = openAiService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/advisor")
    public Map<String, Object> getAdvisorAnalysis(@Valid @RequestBody AdvisorRequest req) {
        String missionId = req.missionId();
        Authz.assertMissionAccess(missionId);

        Mission mission = missionRepo.findById(missionId);
        List<CrewMember> crew = crewRepo.findByMissionId(missionId);
        List<ShipResource> resources = resourceRepo.findByMissionId(missionId);
        List<MissionEvent> activeEvents = eventRepo.findUnresolvedByMissionId(missionId);
        List<ChecklistItem> checklists = checklistRepo.findByMissionId(missionId).stream()
                .filter(c -> c.getSol() == mission.getCurrentSol())
                .collect(java.util.stream.Collectors.toList());

        PhaseDef phaseDef = GameConstants.getPhaseDef(mission.getPhase());
        double signalMinutes = GameConstants.getSignalMinutes(mission.getDistanceKm());

        AdvisorAnalysis analysis = openAiService.generateAdvisorAnalysis(
                mission, phaseDef.name(), signalMinutes, crew, resources, activeEvents, checklists);

        try {
            AdvisorLog log = new AdvisorLog();
            log.setId(UUID.randomUUID().toString());
            log.setMissionId(missionId);
            log.setTurnNumber(mission.getCurrentTurn());
            log.setContextData(objectMapper.writeValueAsString(Map.of(
                    "crew", crew, "resources", resources, "activeEvents", activeEvents)));
            log.setAdviceText(objectMapper.writeValueAsString(analysis));
            log.setRiskScore(analysis.getRiscoMissao());
            log.setGeneratedAt(Instant.now());
            advisorLogRepo.insert(log);
        } catch (Exception e) {
            log.warn("Falha ao salvar advisor log para missão {}", missionId, e);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("situacao_geral", analysis.getSituacaoGeral());
        result.put("avaliacao", analysis.getAvaliacao());
        result.put("prioridades", analysis.getPrioridades());
        result.put("risco_missao", analysis.getRiscoMissao());
        result.put("distancia_terra", analysis.getDistanciaTerra());
        result.put("tempo_sinal", analysis.getTempoSinal());
        result.put("nota_cientifica", analysis.getNotaCientifica());
        result.put("savedAt", Instant.now().toString());
        return result;
    }
}
