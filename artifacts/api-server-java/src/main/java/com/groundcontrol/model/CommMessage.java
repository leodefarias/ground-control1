package com.groundcontrol.model;

import java.time.Instant;

public class CommMessage {

    private String id;
    private String missionId;
    private int turnNumber;
    private String sender;
    private String senderRole;
    private String message;
    private boolean isFromCrew;
    private boolean isAutonomous;
    private int arrivesAtTurn;
    private boolean isRead;
    private Instant sentAt;

    public CommMessage() {}

    public CommMessage(String id, String missionId, int turnNumber, String sender, String senderRole,
                       String message, boolean isFromCrew, boolean isAutonomous,
                       int arrivesAtTurn, boolean isRead, Instant sentAt) {
        this.id = id;
        this.missionId = missionId;
        this.turnNumber = turnNumber;
        this.sender = sender;
        this.senderRole = senderRole;
        this.message = message;
        this.isFromCrew = isFromCrew;
        this.isAutonomous = isAutonomous;
        this.arrivesAtTurn = arrivesAtTurn;
        this.isRead = isRead;
        this.sentAt = sentAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public boolean isFromCrew() { return isFromCrew; }
    public void setFromCrew(boolean fromCrew) { isFromCrew = fromCrew; }

    public boolean isAutonomous() { return isAutonomous; }
    public void setAutonomous(boolean autonomous) { isAutonomous = autonomous; }

    public int getArrivesAtTurn() { return arrivesAtTurn; }
    public void setArrivesAtTurn(int arrivesAtTurn) { this.arrivesAtTurn = arrivesAtTurn; }

    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
}
