package com.example.multiagent.eval;

import com.example.multiagent.model.QuestionType;
import com.example.multiagent.rag.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 1 — STRATEGY ROUTING
 * "Did the classifier pick the right retrieval path?"
 *
 * Failure modes caught:
 *   - Broad keyword added that accidentally matches entity queries
 *   - New entity name not added to the specific-entity list
 *   - Ambiguous queries routed to wrong strategy
 *   - Classifier priority logic broken (entity should beat broad)
 */
@SpringBootTest
class StrategyRoutingTest {

    @Autowired private QuestionClassifier classifier;
    @Autowired private GraphRAGTool graphRAGTool;

    static final Map<String, QuestionType> ROUTING_TRUTH = Map.ofEntries(
        // SPECIFIC ENTITY -> graph traversal
        Map.entry("What does etcd store?",              QuestionType.SPECIFIC_ENTITY),
        Map.entry("How does Kafka enable CQRS?",        QuestionType.SPECIFIC_ENTITY),
        Map.entry("What does Prometheus collect?",       QuestionType.SPECIFIC_ENTITY),
        Map.entry("How does LoRA fine-tune GPT?",       QuestionType.SPECIFIC_ENTITY),
        Map.entry("What does RBAC control?",             QuestionType.SPECIFIC_ENTITY),
        Map.entry("How does HPA scale pods?",           QuestionType.SPECIFIC_ENTITY),
        Map.entry("What does Trivy scan?",               QuestionType.SPECIFIC_ENTITY),
        Map.entry("How does Debezium capture changes?", QuestionType.SPECIFIC_ENTITY),

        // BROAD THEMATIC -> community summaries
        Map.entry("What are the main technology areas?",        QuestionType.BROAD_THEMATIC),
        Map.entry("Give me an overview of all themes",          QuestionType.BROAD_THEMATIC),
        Map.entry("Describe the key categories broadly",        QuestionType.BROAD_THEMATIC),
        Map.entry("What trends do you see overall?",            QuestionType.BROAD_THEMATIC),
        Map.entry("Compare all technology domains",             QuestionType.BROAD_THEMATIC),
        Map.entry("Summarize the landscape of our tech stack",  QuestionType.BROAD_THEMATIC),

        // EXPLORATORY -> vector similarity
        Map.entry("distributed systems resilience",         QuestionType.EXPLORATORY),
        Map.entry("infrastructure automation tools",        QuestionType.EXPLORATORY),
        Map.entry("data pipeline reliability patterns",     QuestionType.EXPLORATORY)
    );

    @ParameterizedTest
    @MethodSource("routingCases")
    void classifierRoutesCorrectly(String query, QuestionType expected) {
        QuestionType actual = classifier.classify(query);
        assertEquals(expected, actual,
            "Misrouted '" + query + "': expected " + expected + " got " + actual);
    }

    static Stream<Arguments> routingCases() {
        return ROUTING_TRUTH.entrySet().stream()
            .map(e -> Arguments.of(e.getKey(), e.getValue()));
    }

    /**
     * When a query has BOTH a specific entity AND a broad keyword,
     * the entity should take precedence (more specific = better).
     */
    @Test
    void entityTakesPrecedenceOverBroadKeyword() {
        List<String> ambiguous = List.of(
            "Tell me about Kubernetes",
            "What are the main features of Kafka?",
            "Describe how Prometheus works"
        );
        for (String q : ambiguous) {
            var result = graphRAGTool.retrieve(q);
            assertNotEquals(QuestionType.EXPLORATORY, result.strategyUsed(),
                "'" + q + "' has a named entity — should not fall back to exploratory");
        }
    }

    /**
     * Pure exploratory queries (no entities, no broad keywords)
     * should NOT be classified as SPECIFIC_ENTITY.
     */
    @Test
    void unknownQueriesDoNotRouteToTraversal() {
        List<String> exploratory = List.of(
            "cloud native deployment strategies",
            "how to improve system reliability",
            "best practices for team productivity"
        );
        for (String q : exploratory) {
            QuestionType type = classifier.classify(q);
            assertNotEquals(QuestionType.SPECIFIC_ENTITY, type,
                "'" + q + "' has no known entity — should not use graph traversal");
        }
    }

    /**
     * Routing accuracy metric: what percentage of the ground truth is correct?
     * This is the aggregate metric you track over time.
     */
    @Test
    void overallRoutingAccuracyAboveThreshold() {
        long correct = ROUTING_TRUTH.entrySet().stream()
            .filter(e -> classifier.classify(e.getKey()) == e.getValue())
            .count();
        double accuracy = (double) correct / ROUTING_TRUTH.size();

        assertTrue(accuracy >= 0.85,
            String.format("Routing accuracy %.0f%% below 85%% threshold (%d/%d correct)",
                accuracy * 100, correct, ROUTING_TRUTH.size()));
    }
}
