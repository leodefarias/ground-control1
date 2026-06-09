package com.groundcontrol.model;

import java.time.Instant;

public class CrewMember {

    private String id;
    private String missionId;
    private String crewId;
    private String crewName;
    private String role;
    private double health;
    private double morale;
    private double fatigue;
    private String status;
    private String currentTaskId;
    private String currentOrderId;
    private Integer taskEndsAtTurn;
    private Instant updatedAt;

    public CrewMember() {}

    public CrewMember(String id, String missionId, String crewId, String crewName, String role,
                      double health, double morale, double fatigue, String status,
                      String currentTaskId, String currentOrderId, Integer taskEndsAtTurn,
                      Instant updatedAt) {
        this.id = id;
        this.missionId = missionId;
        this.crewId = crewId;
        this.crewName = crewName;
        this.role = role;
        this.health = health;
        this.morale = morale;
        this.fatigue = fatigue;
        this.status = status;
        this.currentTaskId = currentTaskId;
        this.currentOrderId = currentOrderId;
        this.taskEndsAtTurn = taskEndsAtTurn;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public String getCrewId() { return crewId; }
    public void setCrewId(String crewId) { this.crewId = crewId; }

    public String getCrewName() { return crewName; }
    public void setCrewName(String crewName) { this.crewName = crewName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public double getHealth() { return health; }
    public void setHealth(double health) { this.health = health; }

    public double getMorale() { return morale; }
    public void setMorale(double morale) { this.morale = morale; }

    public double getFatigue() { return fatigue; }
    public void setFatigue(double fatigue) { this.fatigue = fatigue; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCurrentTaskId() { return currentTaskId; }
    public void setCurrentTaskId(String currentTaskId) { this.currentTaskId = currentTaskId; }

    public String getCurrentOrderId() { return currentOrderId; }
    public void setCurrentOrderId(String currentOrderId) { this.currentOrderId = currentOrderId; }

    public Integer getTaskEndsAtTurn() { return taskEndsAtTurn; }
    public void setTaskEndsAtTurn(Integer taskEndsAtTurn) { this.taskEndsAtTurn = taskEndsAtTurn; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
