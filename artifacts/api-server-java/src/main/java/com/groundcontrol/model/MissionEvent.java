package com.groundcontrol.model;

import java.time.Instant;

public class MissionEvent {

    private String id;
    private String missionId;
    private int turnNumber;
    private String eventId;
    private String eventName;
    private String severity;
    private String description;
    private boolean isResolved;
    private boolean isBlackout;
    private String resolvedBy;
    private String affectedCrewId;
    private Instant occurredAt;
    private Instant deadlineAt;

    public MissionEvent() {}

    public MissionEvent(String id, String missionId, int turnNumber, String eventId, String eventName,
                        String severity, String description, boolean isResolved, boolean isBlackout,
                        String resolvedBy, String affectedCrewId, Instant occurredAt, Instant deadlineAt) {
        this.id = id;
        this.missionId = missionId;
        this.turnNumber = turnNumber;
        this.eventId = eventId;
        this.eventName = eventName;
        this.severity = severity;
        this.description = description;
        this.isResolved = isResolved;
        this.isBlackout = isBlackout;
        this.resolvedBy = resolvedBy;
        this.affectedCrewId = affectedCrewId;
        this.occurredAt = occurredAt;
        this.deadlineAt = deadlineAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isResolved() { return isResolved; }
    public void setResolved(boolean resolved) { isResolved = resolved; }

    public boolean isBlackout() { return isBlackout; }
    public void setBlackout(boolean blackout) { isBlackout = blackout; }

    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }

    public String getAffectedCrewId() { return affectedCrewId; }
    public void setAffectedCrewId(String affectedCrewId) { this.affectedCrewId = affectedCrewId; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }

    public Instant getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(Instant deadlineAt) { this.deadlineAt = deadlineAt; }
}
