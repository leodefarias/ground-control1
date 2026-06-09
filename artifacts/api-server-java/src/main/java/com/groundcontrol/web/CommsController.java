package com.groundcontrol.web;

import com.groundcontrol.model.CommMessage;
import com.groundcontrol.model.Mission;
import com.groundcontrol.repository.CommsRepository;
import com.groundcontrol.repository.MissionRepository;
import com.groundcontrol.security.Authz;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class CommsController {

    private final MissionRepository missionRepo;
    private final CommsRepository commsRepo;

    public CommsController(MissionRepository missionRepo, CommsRepository commsRepo) {
        this.missionRepo = missionRepo;
        this.commsRepo = commsRepo;
    }

    @GetMapping("/comms/{missionId}")
    public Map<String, Object> getComms(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        Mission mission = missionRepo.findById(missionId);

        List<CommMessage> messages = commsRepo.findByMissionIdAndArrivedByTurn(missionId, mission.getCurrentTurn());
        long unreadCount = messages.stream().filter(m -> !m.isRead()).count();

        commsRepo.markReadUpToTurn(missionId, mission.getCurrentTurn());

        return Map.of(
                "messages", messages,
                "unreadCount", unreadCount
        );
    }
}
