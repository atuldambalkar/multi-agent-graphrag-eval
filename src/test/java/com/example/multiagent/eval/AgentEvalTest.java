package com.example.multiagent.eval;

import com.example.multiagent.agent.*;
import com.example.multiagent.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 2 — AGENT-LEVEL EVALS
 * Tests each agent's contract in isolation.
 *
 * Failure modes caught:
 *   - Planner producing too few/many sub-questions
 *   - Researcher missing one of its tools (graph or web)
 *   - Writer dropping required report sections
 *   - Agent returning empty or malformed output
 */
@SpringBootTest
class AgentEvalTest {

    @Autowired private PlannerAgent planner;
    @Autowired private ResearcherAgent researcher;
    @Autowired private WriterAgent writer;

    // ── PLANNER ────────────────────────────────────────────────

    @Test
    void plannerProduces2to5SubQuestions() throws Exception {
        AgentTask task = new AgentTask("plan", AgentRole.PLANNER, "Kubernetes architecture", null);
        String plan = planner.execute(task);

        long qCount = Arrays.stream(plan.split("\n"))
            .filter(l -> l.startsWith("Q:")).count();

        assertTrue(qCount >= 2 && qCount <= 5,
            "Should produce 2-5 sub-questions, got " + qCount);
    }

    @Test
    void plannerSubQuestionsAreSubstantive() throws Exception {
        AgentTask task = new AgentTask("plan", AgentRole.PLANNER, "Machine learning trends", null);
        String plan = planner.execute(task);

        for (String line : plan.split("\n")) {
            if (line.startsWith("Q:")) {
                String q = line.substring(2).trim();
                assertTrue(q.length() > 15, "Sub-question too short: '" + q + "'");
                assertTrue(q.contains("?") || q.toLowerCase().contains("how")
                    || q.toLowerCase().contains("what"),
                    "Sub-question doesn't look like a question: '" + q + "'");
            }
        }
    }

    @Test
    void plannerHandlesUnknownTopics() throws Exception {
        AgentTask task = new AgentTask("plan", AgentRole.PLANNER, "quantum computing", null);
        String plan = planner.execute(task);

        long qCount = Arrays.stream(plan.split("\n"))
            .filter(l -> l.startsWith("Q:")).count();
        assertTrue(qCount >= 2, "Should produce fallback questions for unknown topics");
    }

    // ── RESEARCHER ─────────────────────────────────────────────

    @Test
    void researcherCombinesBothSources() throws Exception {
        AgentTask task = new AgentTask("research", AgentRole.RESEARCHER,
            "How does Kubernetes handle auto-scaling?", null);
        String result = researcher.execute(task);

        assertTrue(result.contains("Knowledge Graph"), "Should include graph results");
        assertTrue(result.contains("Web Search"), "Should include web results");
    }

    @Test
    void researcherOutputIsSubstantive() throws Exception {
        AgentTask task = new AgentTask("research", AgentRole.RESEARCHER,
            "What does etcd store?", null);
        String result = researcher.execute(task);

        assertTrue(result.length() > 200,
            "Research output too short (" + result.length() + " chars) — tool may have failed silently");
    }

    @Test
    void researcherSetsMetadata() throws Exception {
        AgentTask task = new AgentTask("research", AgentRole.RESEARCHER,
            "How does Kafka enable CQRS?", null);
        researcher.execute(task);

        assertTrue(task.getMetadata().containsKey("retrieval_strategy"),
            "Researcher should set retrieval_strategy in metadata");
        assertTrue(task.getMetadata().containsKey("entities_found"),
            "Researcher should set entities_found in metadata");
    }

    // ── WRITER ─────────────────────────────────────────────────

    @Test
    void writerProducesStructuredReport() throws Exception {
        AgentTask task = new AgentTask("write", AgentRole.WRITER,
            "## Research: sample findings\nSome content here...", null);
        task.getMetadata().put("original_topic", "Kubernetes");
        task.getMetadata().put("retrieval_strategies", "SPECIFIC_ENTITY");

        String report = writer.execute(task);

        assertTrue(report.contains("# Research Report"), "Missing report title");
        assertTrue(report.contains("## Executive Summary"), "Missing executive summary");
        assertTrue(report.contains("## Methodology"), "Missing methodology section");
        assertTrue(report.contains("## Conclusions"), "Missing conclusions");
    }

    @Test
    void writerIncludesOriginalTopic() throws Exception {
        AgentTask task = new AgentTask("write", AgentRole.WRITER, "findings...", null);
        task.getMetadata().put("original_topic", "Microservices patterns");
        task.getMetadata().put("retrieval_strategies", "BROAD_THEMATIC");

        String report = writer.execute(task);

        assertTrue(report.contains("Microservices patterns"),
            "Report should reference the original topic");
    }

    @Test
    void writerReportIsSubstantive() throws Exception {
        AgentTask task = new AgentTask("write", AgentRole.WRITER,
            "## Research findings\nDetailed content here...", null);
        task.getMetadata().put("original_topic", "Test");
        task.getMetadata().put("retrieval_strategies", "HYBRID");

        String report = writer.execute(task);

        assertTrue(report.length() > 500,
            "Report too short (" + report.length() + " chars)");
    }
}
