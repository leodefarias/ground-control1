package com.groundcontrol.model;

import java.time.Instant;

public class Mission {

    private String id;
    private String playerName;
    private String missionName;
    private int currentTurn;
    private int currentSol;
    private int missionDay;
    private int phase;
    private double distanceKm;
    private double score;
    private boolean inBlackout;
    private Integer blackoutEndsAtTurn;
    private String status;
    private Instant startedAt;
    private Instant updatedAt;

    public Mission() {}

    public Mission(String id, String playerName, String missionName, int currentTurn, int currentSol,
                   int missionDay, int phase, double distanceKm, double score, boolean inBlackout,
                   Integer blackoutEndsAtTurn, String status, Instant startedAt, Instant updatedAt) {
        this.id = id;
        this.playerName = playerName;
        this.missionName = missionName;
        this.currentTurn = currentTurn;
        this.currentSol = currentSol;
        this.missionDay = missionDay;
        this.phase = phase;
        this.distanceKm = distanceKm;
        this.score = score;
        this.inBlackout = inBlackout;
        this.blackoutEndsAtTurn = blackoutEndsAtTurn;
        this.status = status;
        this.startedAt = startedAt;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    public String getMissionName() { return missionName; }
    public void setMissionName(String missionName) { this.missionName = missionName; }

    public int getCurrentTurn() { return currentTurn; }
    public void setCurrentTurn(int currentTurn) { this.currentTurn = currentTurn; }

    public int getCurrentSol() { return currentSol; }
    public void setCurrentSol(int currentSol) { this.currentSol = currentSol; }

    public int getMissionDay() { return missionDay; }
    public void setMissionDay(int missionDay) { this.missionDay = missionDay; }

    public int getPhase() { return phase; }
    public void setPhase(int phase) { this.phase = phase; }

    public double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(double distanceKm) { this.distanceKm = distanceKm; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public boolean isInBlackout() { return inBlackout; }
    public void setInBlackout(boolean inBlackout) { this.inBlackout = inBlackout; }

    public Integer getBlackoutEndsAtTurn() { return blackoutEndsAtTurn; }
    public void setBlackoutEndsAtTurn(Integer blackoutEndsAtTurn) { this.blackoutEndsAtTurn = blackoutEndsAtTurn; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
