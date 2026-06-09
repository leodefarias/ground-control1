package com.groundcontrol.service;

import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.model.Mission;
import com.groundcontrol.repository.MissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class MissionTickerService {

    private static final Logger log = LoggerFactory.getLogger(MissionTickerService.class);

    private final MissionRepository missionRepo;
    private final GameEngineService gameEngine;

    public MissionTickerService(MissionRepository missionRepo, GameEngineService gameEngine) {
        this.missionRepo = missionRepo;
        this.gameEngine = gameEngine;
    }

    // Fires every 5s regardless of prior execution completing — mirrors setInterval(5000)
    @Scheduled(fixedRate = 5000)
    public void tick() {
        try {
            List<Mission> activeMissions = missionRepo.findAllActive();
            for (Mission mission : activeMissions) {
                long thresholdMs = mission.isInBlackout()
                        ? GameConstants.BLACKOUT_TICK_MS
                        : GameConstants.NORMAL_TICK_MS;
                long msElapsed = Instant.now().toEpochMilli() - mission.getUpdatedAt().toEpochMilli();
                if (msElapsed < thresholdMs) continue;
                try {
                    gameEngine.tickMission(mission.getId());
                } catch (Exception e) {
                    log.warn("[AutoTicker] tick falhou para missão {}", mission.getId(), e);
                }
            }
        } catch (Exception e) {
            log.warn("[AutoTicker] erro ao buscar missões ativas", e);
        }
    }
}
