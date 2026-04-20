package com.example.multiagent.model;
import java.time.Instant;
import java.util.*;

public class AgentTask {
    private final String id;
    private final String parentTaskId;
    private AgentRole assignedTo;
    private TaskStatus status;
    private String description;
    private String payload;
    private String result;
    private final Instant createdAt;
    private Instant completedAt;
    private final Map<String, String> metadata;

    public AgentTask(String description, AgentRole assignedTo, String payload, String parentTaskId) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.parentTaskId = parentTaskId;
        this.assignedTo = assignedTo;
        this.status = TaskStatus.PENDING;
        this.description = description;
        this.payload = payload;
        this.createdAt = Instant.now();
        this.metadata = new LinkedHashMap<>();
    }
    public String getId() { return id; }
    public String getParentTaskId() { return parentTaskId; }
    public AgentRole getAssignedTo() { return assignedTo; }
    public void setAssignedTo(AgentRole r) { this.assignedTo = r; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus s) { this.status = s; }
    public String getDescription() { return description; }
    public String getPayload() { return payload; }
    public void setPayload(String p) { this.payload = p; }
    public String getResult() { return result; }
    public void setResult(String r) { this.result = r; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant i) { this.completedAt = i; }
    public Map<String, String> getMetadata() { return metadata; }
    @Override public String toString() { return "[Task " + id + " | " + assignedTo + " -> " + status + "]"; }
}
