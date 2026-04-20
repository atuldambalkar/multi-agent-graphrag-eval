package com.example.multiagent.service;

import com.example.multiagent.agent.Agent;
import com.example.multiagent.graph.InMemoryGraphStore;
import com.example.multiagent.model.*;
import com.example.multiagent.queue.SharedTaskQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * SUPERVISOR — Pipeline Orchestrator.
 * Planner(1) -> Researcher(N concurrent) -> Writer(1).
 *
 * INTERVIEW: Supervisor pattern (central routing), fan-out/fan-in (scatter-gather),
 * agent handoff (output N -> input N+1), quality gates, DAG tracing via parentTaskId.
 */
@Service
public class SupervisorService {
    private static final Logger log = LoggerFactory.getLogger(SupervisorService.class);
    private final SharedTaskQueue taskQueue;
    private final Map<AgentRole, Agent> agents;
    private final InMemoryGraphStore graphStore;
    private final SimpMessagingTemplate ws;
    private final ExecutorService executor = Executors.newFixedThreadPool(6);

    public SupervisorService(SharedTaskQueue q, List<Agent> beans, InMemoryGraphStore g, SimpMessagingTemplate ws) {
        this.taskQueue = q; this.graphStore = g; this.ws = ws;
        this.agents = beans.stream().collect(Collectors.toMap(Agent::getRole, a -> a));
        log.info("Supervisor ready | Agents: {} | Graph: {} entities", agents.keySet(), g.getAllEntities().size());
    }

    public CompletableFuture<Map<String, Object>> runPipeline(String userQuery) {
        return CompletableFuture.supplyAsync(() -> {
            try { return executePipeline(userQuery); }
            catch (Exception e) { log.error("Pipeline failed", e); return Map.of("report", "Error: " + e.getMessage()); }
        }, executor);
    }

    private Map<String, Object> executePipeline(String userQuery) throws Exception {
        long start = System.currentTimeMillis();
        log.info("=== PIPELINE START: {} ===", userQuery);

        // Step 1: Planner
        AgentTask planTask = new AgentTask("Decompose query", AgentRole.PLANNER, userQuery, null);
        planTask.getMetadata().put("original_topic", userQuery);
        emit(planTask, "STARTED", "Planner decomposing query...");
        String plan = dispatch(planTask);
        emit(planTask, "COMPLETED", "Plan created");
        emit(planTask, "HANDOFF", "Handing off to Researcher(s)");

        // Step 2: Researchers (concurrent fan-out)
        String[] lines = plan.split("\n");
        List<CompletableFuture<String>> futures = new ArrayList<>();
        List<String> strategies = Collections.synchronizedList(new ArrayList<>());
        for (String line : lines) {
            String q = line.replaceFirst("^Q:\\s*", "").trim();
            if (q.isEmpty()) continue;
            AgentTask rt = new AgentTask("Research: " + q, AgentRole.RESEARCHER, q, planTask.getId());
            rt.getMetadata().put("original_topic", userQuery);
            emit(rt, "STARTED", "Researching: " + q.substring(0, Math.min(q.length(), 50)));
            futures.add(CompletableFuture.supplyAsync(() -> {
                try {
                    String result = dispatch(rt);
                    strategies.add(rt.getMetadata().getOrDefault("retrieval_strategy", "HYBRID"));
                    emit(rt, "COMPLETED", "Done [" + rt.getMetadata().getOrDefault("retrieval_strategy","") + "]");
                    return result;
                } catch (Exception e) { return "Error: " + e.getMessage(); }
            }, executor));
        }
        // Fan-in barrier
        StringBuilder allResearch = new StringBuilder();
        for (CompletableFuture<String> f : futures) allResearch.append(f.get()).append("\n");
        emit(planTask, "HANDOFF", "All research complete -> Writer");

        // Step 3: Writer
        AgentTask wt = new AgentTask("Compose report", AgentRole.WRITER, allResearch.toString(), planTask.getId());
        wt.getMetadata().put("original_topic", userQuery);
        wt.getMetadata().put("retrieval_strategies", String.join(", ", strategies));
        emit(wt, "STARTED", "Writer composing report...");
        String report = dispatch(wt);
        emit(wt, "COMPLETED", "Report complete!");

        long elapsed = System.currentTimeMillis() - start;
        log.info("=== PIPELINE COMPLETE in {}ms ===", elapsed);

        // Collect metadata
        List<String> allEntities = taskQueue.getAllTasks().stream()
            .filter(t -> t.getAssignedTo() == AgentRole.RESEARCHER)
            .map(t -> t.getMetadata().getOrDefault("entities_found", ""))
            .filter(s -> !s.isBlank()).flatMap(s -> Arrays.stream(s.split(",\\s*")))
            .distinct().collect(Collectors.toList());

        return Map.of("report", report, "entities", allEntities, "strategies", strategies,
            "elapsedMs", elapsed, "graphStats", Map.of(
                "totalEntities", graphStore.getAllEntities().size(),
                "totalRelations", graphStore.getAllRelations().size(),
                "totalCommunities", graphStore.getAllCommunities().size()));
    }

    private String dispatch(AgentTask task) throws Exception {
        Agent agent = agents.get(task.getAssignedTo());
        task.setStatus(TaskStatus.IN_PROGRESS);
        taskQueue.enqueue(task);
        String result = agent.execute(task);
        task.setResult(result);
        taskQueue.complete(task);
        return result;
    }
    private void emit(AgentTask task, String type, String msg) {
        ws.convertAndSend("/topic/pipeline", PipelineEvent.of(task, type, msg));
    }
    public List<AgentTask> getTaskHistory() { return taskQueue.getAllTasks(); }
}
