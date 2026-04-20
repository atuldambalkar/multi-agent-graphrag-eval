package com.example.multiagent.queue;

import com.example.multiagent.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.*;

/**
 * Role-partitioned task queue — backbone of inter-agent communication.
 * Production: Kafka topics / Redis Streams / SQS per role.
 * Agents only see their own queue. Supervisor writes; agents read.
 */
@Component
public class SharedTaskQueue {
    private static final Logger log = LoggerFactory.getLogger(SharedTaskQueue.class);
    private final Map<AgentRole, BlockingQueue<AgentTask>> queues = new ConcurrentHashMap<>();
    private final Map<String, AgentTask> completedTasks = new ConcurrentHashMap<>();
    private final List<AgentTask> allTasks = new CopyOnWriteArrayList<>();

    public SharedTaskQueue() { for (AgentRole r : AgentRole.values()) queues.put(r, new LinkedBlockingQueue<>()); }
    public void enqueue(AgentTask t) { allTasks.add(t); queues.get(t.getAssignedTo()).offer(t); }
    public void complete(AgentTask t) { t.setStatus(TaskStatus.COMPLETED); t.setCompletedAt(java.time.Instant.now()); completedTasks.put(t.getId(), t); }
    public List<AgentTask> getAllTasks() { return Collections.unmodifiableList(allTasks); }
}
