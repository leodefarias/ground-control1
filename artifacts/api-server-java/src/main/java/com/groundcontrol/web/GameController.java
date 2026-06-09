package com.groundcontrol.web;

import com.groundcontrol.config.BadRequestException;
import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.model.Mission;
import com.groundcontrol.repository.MissionRepository;
import com.groundcontrol.security.Authz;
import com.groundcontrol.security.JwtService;
import com.groundcontrol.service.AuditService;
import com.groundcontrol.service.GameEngineService;
import com.groundcontrol.service.GameEngineService.GameState;
import com.groundcontrol.web.dto.StartGameRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
public class GameController {

    private static final Logger log = LoggerFactory.getLogger(GameController.class);

    private final GameEngineService gameEngine;
    private final MissionRepository missionRepo;
    private final JwtService jwtService;
    private final AuditService audit;

    public GameController(GameEngineService gameEngine, MissionRepository missionRepo,
                          JwtService jwtService, AuditService audit) {
        this.gameEngine = gameEngine;
        this.missionRepo = missionRepo;
        this.jwtService = jwtService;
        this.audit = audit;
    }

    @PostMapping("/game/start")
    public GameState start(@Valid @RequestBody StartGameRequest req, HttpServletRequest http) {
        GameState state = gameEngine.startMission(req.playerName().trim());
        // Emite o token do jogador, escopado à missão recém-criada (privilégio mínimo — slide 14).
        state.token = jwtService.issue(state.mission.id, Authz.USER, state.mission.id);
        audit.record(state.mission.id, "GAME_START", state.mission.id, HttpUtils.clientIp(http), "SUCCESS");
        return state;
    }

    @GetMapping("/game/{missionId}/state")
    public GameState state(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        Mission mission = missionRepo.findById(missionId);

        if ("active".equals(mission.getStatus())) {
            long thresholdMs = mission.isInBlackout()
                    ? GameConstants.BLACKOUT_TICK_MS
                    : GameConstants.NORMAL_TICK_MS;
            long msElapsed = Instant.now().toEpochMilli() - mission.getUpdatedAt().toEpochMilli();
            if (msElapsed >= thresholdMs) {
                try {
                    return gameEngine.tickMission(missionId);
                } catch (Exception e) {
                    log.warn("Tick automático falhou para missão {}", missionId, e);
                }
            }
        }

        return gameEngine.getFullState(missionId);
    }

    @PostMapping("/game/{missionId}/tick")
    public GameState tick(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        return gameEngine.tickMission(missionId);
    }

    @PostMapping("/game/{missionId}/pause")
    public GameState pause(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        missionRepo.findById(missionId); // 404 if missing
        if (missionRepo.pauseMission(missionId) == 0) {
            throw new BadRequestException("Só é possível pausar uma missão ativa");
        }
        return gameEngine.getFullState(missionId);
    }

    @PostMapping("/game/{missionId}/resume")
    public GameState resume(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        missionRepo.findById(missionId); // 404 if missing
        if (missionRepo.resumeMission(missionId) == 0) {
            throw new BadRequestException("Só é possível retomar uma missão pausada");
        }
        return gameEngine.getFullState(missionId);
    }
}
