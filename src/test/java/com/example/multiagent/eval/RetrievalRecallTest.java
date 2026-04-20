package com.example.multiagent.eval;

import com.example.multiagent.graph.*;
import com.example.multiagent.graph.InMemoryGraphStore.TraversalResult;
import com.example.multiagent.rag.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.*;
import java.util.stream.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 1 — RETRIEVAL RECALL
 * "Did we find everything we should have?"
 *
 * Failure modes caught:
 *   - Traversal depth too shallow (missing 2-hop entities)
 *   - Entity extraction missing keyword aliases
 *   - Community membership incomplete after graph changes
 *   - Vector index not updated after new entities added
 */
@SpringBootTest
class RetrievalRecallTest {

    @Autowired private GraphRAGTool graphRAGTool;
    @Autowired private InMemoryGraphStore graphStore;

    /** Ground truth: query -> minimum entities that MUST be found */
    static final Map<String, Set<String>> RECALL_GROUND_TRUTH = Map.of(
        "How does Kubernetes handle auto-scaling?",
            Set.of("HPA", "VPA", "Kubernetes"),
        "What does etcd store in Kubernetes?",
            Set.of("etcd", "Kubernetes"),
        "How does the Saga pattern work with Kafka?",
            Set.of("Saga Pattern", "Kafka"),
        "What are the fine-tuning methods for LLMs?",
            Set.of("LoRA", "GPT"),
        "How does Prometheus collect metrics?",
            Set.of("Prometheus", "Metrics")
    );

    @ParameterizedTest
    @MethodSource("recallCases")
    void recallAboveThreshold(String query, Set<String> expected) {
        var result = graphRAGTool.retrieve(query);
        long found = expected.stream()
            .filter(exp -> result.entitiesFound().stream()
                .anyMatch(e -> e.equalsIgnoreCase(exp)))
            .count();
        double recall = (double) found / expected.size();

        assertTrue(recall >= 0.66,
            String.format("Recall %.0f%% below 66%% for '%s'. Expected: %s, Found: %s",
                recall * 100, query, expected, result.entitiesFound()));
    }

    static Stream<Arguments> recallCases() {
        return RECALL_GROUND_TRUTH.entrySet().stream()
            .map(e -> Arguments.of(e.getKey(), e.getValue()));
    }

    @Test
    void twoHopTraversalFindsTransitiveEntities() {
        var results = graphStore.traverse("Kubernetes", 2);
        Set<String> found = results.stream()
            .map(TraversalResult::target).collect(Collectors.toSet());

        // 1-hop targets
        assertTrue(found.contains("etcd"), "1-hop: etcd missing");
        assertTrue(found.contains("Pod"), "1-hop: Pod missing");
        assertTrue(found.contains("HPA"), "1-hop: HPA missing");

        // 2-hop targets (via intermediate nodes)
        assertTrue(found.contains("Cluster State"),
            "2-hop: Cluster State should be reachable via etcd->STORES");
        assertTrue(found.contains("CoreDNS"),
            "2-hop: CoreDNS should be reachable via Service->DISCOVERED_BY");
    }

    @Test
    void oneHopTraversalDoesNotFindTwoHopEntities() {
        var results = graphStore.traverse("Kubernetes", 1);
        Set<String> found = results.stream()
            .map(TraversalResult::target).collect(Collectors.toSet());

        // Direct neighbors should be present
        assertTrue(found.contains("etcd"), "1-hop should find etcd");
        // But 2-hop entities should NOT be present
        assertFalse(found.contains("Cluster State"),
            "1-hop should NOT find Cluster State (requires 2 hops)");
    }

    @Test
    void communityContainsAllExpectedMembers() {
        List<GraphEntity> members = graphStore.getEntitiesInCommunity(0);
        Set<String> names = members.stream().map(GraphEntity::getName).collect(Collectors.toSet());

        for (String exp : List.of("Kubernetes", "etcd", "Pod", "Service", "HPA", "VPA")) {
            assertTrue(names.contains(exp),
                exp + " missing from Container Orchestration community");
        }
    }

    @Test
    void allEntitiesHaveEmbeddings() {
        long missing = graphStore.getAllEntities().stream()
            .filter(e -> e.getEmbedding() == null).count();
        assertEquals(0, missing,
            missing + " entities have null embeddings — vector search will miss them");
    }

    @Test
    void allEntitiesHaveCommunityAssignment() {
        long unassigned = graphStore.getAllEntities().stream()
            .filter(e -> e.getCommunityId() == -1).count();
        assertEquals(0, unassigned,
            unassigned + " entities have no community — broad queries will miss them");
    }
}
