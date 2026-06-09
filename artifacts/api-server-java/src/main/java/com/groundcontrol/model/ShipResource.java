package com.groundcontrol.model;

import java.time.Instant;

public class ShipResource {

    private String id;
    private String missionId;
    private String resourceKey;
    private double currentValue;
    private double maxValue;
    private Instant updatedAt;

    public ShipResource() {}

    public ShipResource(String id, String missionId, String resourceKey,
                        double currentValue, double maxValue, Instant updatedAt) {
        this.id = id;
        this.missionId = missionId;
        this.resourceKey = resourceKey;
        this.currentValue = currentValue;
        this.maxValue = maxValue;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public String getResourceKey() { return resourceKey; }
    public void setResourceKey(String resourceKey) { this.resourceKey = resourceKey; }

    public double getCurrentValue() { return currentValue; }
    public void setCurrentValue(double currentValue) { this.currentValue = currentValue; }

    public double getMaxValue() { return maxValue; }
    public void setMaxValue(double maxValue) { this.maxValue = maxValue; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
