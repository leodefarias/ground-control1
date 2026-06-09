package com.groundcontrol.web;

import com.groundcontrol.config.MissionNotFoundException;
import com.groundcontrol.model.MissionEvent;
import com.groundcontrol.repository.EventRepository;
import com.groundcontrol.security.Authz;
import com.groundcontrol.web.dto.ResolveEventRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class EventController {

    private final EventRepository eventRepo;

    public EventController(EventRepository eventRepo) {
        this.eventRepo = eventRepo;
    }

    @GetMapping("/events/{missionId}")
    public Map<String, List<MissionEvent>> getEvents(@PathVariable String missionId) {
        Authz.assertMissionAccess(missionId);
        List<MissionEvent> events = eventRepo.findUnresolvedByMissionId(missionId);
        return Map.of("events", events);
    }

    @PostMapping("/events/{eventId}/resolve")
    public MissionEvent resolveEvent(@PathVariable String eventId,
                                     @Valid @RequestBody(required = false) ResolveEventRequest body) {
        MissionEvent event = eventRepo.findById(eventId);
        if (event == null) {
            throw new MissionNotFoundException("Evento não encontrado");
        }
        // Posse: só quem tem acesso à missão do evento pode resolvê-lo.
        Authz.assertMissionAccess(event.getMissionId());

        String resolvedBy = "manual";
        if (body != null && body.resolvedBy() != null && !body.resolvedBy().isBlank()) {
            resolvedBy = Sanitizer.clean(body.resolvedBy());
        }

        eventRepo.markResolved(eventId, resolvedBy);
        return eventRepo.findById(eventId);
    }
}
