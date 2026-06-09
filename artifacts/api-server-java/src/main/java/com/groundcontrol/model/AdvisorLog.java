package com.groundcontrol.model;

import java.time.Instant;

public class AdvisorLog {

    private String id;
    private String missionId;
    private int turnNumber;
    private String contextData;
    private String adviceText;
    private double riskScore;
    private Instant generatedAt;

    public AdvisorLog() {}

    public AdvisorLog(String id, String missionId, int turnNumber, String contextData,
                      String adviceText, double riskScore, Instant generatedAt) {
        this.id = id;
        this.missionId = missionId;
        this.turnNumber = turnNumber;
        this.contextData = contextData;
        this.adviceText = adviceText;
        this.riskScore = riskScore;
        this.generatedAt = generatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public int getTurnNumber() { return turnNumber; }
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }

    public String getContextData() { return contextData; }
    public void setContextData(String contextData) { this.contextData = contextData; }

    public String getAdviceText() { return adviceText; }
    public void setAdviceText(String adviceText) { this.adviceText = adviceText; }

    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
