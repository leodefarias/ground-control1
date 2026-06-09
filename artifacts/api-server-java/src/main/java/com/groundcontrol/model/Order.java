package com.groundcontrol.model;

import java.time.Instant;

public class Order {

    private String id;
    private String missionId;
    private String orderType;
    private String orderName;
    private String targetCrewId;
    private String targetChecklistId;
    private String targetEventId;
    private int executesAtTurn;
    private int sentTurn;
    private String status;
    private String resultText;
    private Instant sentAt;
    private Instant executedAt;
    private int durationTurns;

    public Order() {}

    public Order(String id, String missionId, String orderType, String orderName,
                 String targetCrewId, String targetChecklistId, String targetEventId,
                 int executesAtTurn, int sentTurn, String status, String resultText,
                 Instant sentAt, Instant executedAt, int durationTurns) {
        this.id = id;
        this.missionId = missionId;
        this.orderType = orderType;
        this.orderName = orderName;
        this.targetCrewId = targetCrewId;
        this.targetChecklistId = targetChecklistId;
        this.targetEventId = targetEventId;
        this.executesAtTurn = executesAtTurn;
        this.sentTurn = sentTurn;
        this.status = status;
        this.resultText = resultText;
        this.sentAt = sentAt;
        this.executedAt = executedAt;
        this.durationTurns = durationTurns;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }

    public String getOrderName() { return orderName; }
    public void setOrderName(String orderName) { this.orderName = orderName; }

    public String getTargetCrewId() { return targetCrewId; }
    public void setTargetCrewId(String targetCrewId) { this.targetCrewId = targetCrewId; }

    public String getTargetChecklistId() { return targetChecklistId; }
    public void setTargetChecklistId(String targetChecklistId) { this.targetChecklistId = targetChecklistId; }

    public String getTargetEventId() { return targetEventId; }
    public void setTargetEventId(String targetEventId) { this.targetEventId = targetEventId; }

    public int getExecutesAtTurn() { return executesAtTurn; }
    public void setExecutesAtTurn(int executesAtTurn) { this.executesAtTurn = executesAtTurn; }

    public int getSentTurn() { return sentTurn; }
    public void setSentTurn(int sentTurn) { this.sentTurn = sentTurn; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResultText() { return resultText; }
    public void setResultText(String resultText) { this.resultText = resultText; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }

    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }

    public int getDurationTurns() { return durationTurns; }
    public void setDurationTurns(int durationTurns) { this.durationTurns = durationTurns; }
}
