package com.example.multiagent.model;
import java.time.Instant;
public record PipelineEvent(String taskId, AgentRole agent, String eventType, String message, Instant timestamp) {
    public static PipelineEvent of(AgentTask task, String type, String msg) {
        return new PipelineEvent(task.getId(), task.getAssignedTo(), type, msg, Instant.now());
    }
}
