package com.groundcontrol.model;

public class ChecklistItem {

    private String id;
    private String missionId;
    private int sol;
    private String taskId;
    private String taskName;
    private boolean isCompleted;
    private String assignedCrewId;

    public ChecklistItem() {}

    public ChecklistItem(String id, String missionId, int sol, String taskId, String taskName,
                         boolean isCompleted, String assignedCrewId) {
        this.id = id;
        this.missionId = missionId;
        this.sol = sol;
        this.taskId = taskId;
        this.taskName = taskName;
        this.isCompleted = isCompleted;
        this.assignedCrewId = assignedCrewId;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public int getSol() { return sol; }
    public void setSol(int sol) { this.sol = sol; }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getTaskName() { return taskName; }
    public void setTaskName(String taskName) { this.taskName = taskName; }

    public boolean isCompleted() { return isCompleted; }
    public void setCompleted(boolean completed) { isCompleted = completed; }

    public String getAssignedCrewId() { return assignedCrewId; }
    public void setAssignedCrewId(String assignedCrewId) { this.assignedCrewId = assignedCrewId; }
}
