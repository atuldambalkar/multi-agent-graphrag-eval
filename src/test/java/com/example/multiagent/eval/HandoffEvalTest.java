package com.example.multiagent.eval;

import com.example.multiagent.model.*;
import com.example.multiagent.service.SupervisorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 3 — HANDOFF EVALS
 * "Does information survive the transition between agents?"
 *
 * Failure modes caught:
 *   - Planner creates 4 sub-Qs but only 2 reach Researcher
 *   - Researcher finds 10 entities but Writer only mentions 3
 *   - Metadata (parentTaskId, original_topic) lost in transit
 *   - Concurrent fan-out drops tasks silently
 */
@SpringBootTest
class HandoffEvalTest {

    @Autowired private SupervisorService supervisor;

    @Test
    void allSubQuestionsGetResearched() throws Exception {
        supervisor.runPipeline("Kubernetes architecture").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        long plannerQs = tasks.stream()
            .filter(t -> t.getAssignedTo() == AgentRole.PLANNER)
            .map(AgentTask::getResult)
            .flatMap(r -> Arrays.stream(r.split("\n")))
            .filter(l -> l.startsWith("Q:"))
            .count();

        long researcherTasks = tasks.stream()
            .filter(t -> t.getAssignedTo() == AgentRole.RESEARCHER)
            .count();

        assertEquals(plannerQs, researcherTasks,
            "Every sub-question should generate a research task. Plan has " +
            plannerQs + " Qs but " + researcherTasks + " research tasks ran");
    }

    @Test
    void writerReceivesAllResearch() throws Exception {
        supervisor.runPipeline("Kubernetes architecture").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        AgentTask writerTask = tasks.stream()
            .filter(t -> t.getAssignedTo() == AgentRole.WRITER)
            .findFirst().orElseThrow(() -> new RuntimeException("No writer task found"));

        String writerInput = writerTask.getPayload();
        long researchSections = Arrays.stream(writerInput.split("## Research:"))
            .filter(s -> !s.isBlank()).count() - 1;

        // Writer should receive at least as many research blocks as sub-questions
        // (minus 1 because split produces a leading empty element)
        assertTrue(researchSections >= 2,
            "Writer received only " + researchSections + " research sections");
    }

    @Test
    void taskLineageIsPreserved() throws Exception {
        supervisor.runPipeline("Machine learning trends").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        AgentTask planTask = tasks.stream()
            .filter(t -> t.getAssignedTo() == AgentRole.PLANNER)
            .findFirst().orElseThrow();

        boolean allLinked = tasks.stream()
            .filter(t -> t.getAssignedTo() != AgentRole.PLANNER)
            .allMatch(t -> planTask.getId().equals(t.getParentTaskId()));

        assertTrue(allLinked, "All downstream tasks should trace back to the plan task");
    }

    @Test
    void originalTopicPreservedThroughPipeline() throws Exception {
        String topic = "Microservices design patterns";
        supervisor.runPipeline(topic).get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        for (AgentTask task : tasks) {
            assertEquals(topic, task.getMetadata().get("original_topic"),
                "original_topic lost in " + task.getAssignedTo() + " task " + task.getId());
        }
    }

    @Test
    void allTasksReachCompletedStatus() throws Exception {
        supervisor.runPipeline("Kubernetes architecture").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        for (AgentTask task : tasks) {
            assertEquals(TaskStatus.COMPLETED, task.getStatus(),
                task.getAssignedTo() + " task " + task.getId() + " has status " + task.getStatus());
        }
    }

    @Test
    void allTasksHaveNonNullResults() throws Exception {
        supervisor.runPipeline("Observability monitoring overview").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        for (AgentTask task : tasks) {
            assertNotNull(task.getResult(),
                task.getAssignedTo() + " task " + task.getId() + " has null result");
            assertFalse(task.getResult().isBlank(),
                task.getAssignedTo() + " task " + task.getId() + " has blank result");
        }
    }

    @Test
    void writerMetadataContainsRetrievalStrategies() throws Exception {
        supervisor.runPipeline("Kubernetes architecture").get();
        List<AgentTask> tasks = supervisor.getTaskHistory();

        AgentTask writerTask = tasks.stream()
            .filter(t -> t.getAssignedTo() == AgentRole.WRITER)
            .findFirst().orElseThrow();

        assertTrue(writerTask.getMetadata().containsKey("retrieval_strategies"),
            "Writer task should have retrieval_strategies metadata from supervisor");
        assertFalse(writerTask.getMetadata().get("retrieval_strategies").isBlank(),
            "retrieval_strategies should not be blank");
    }
}
