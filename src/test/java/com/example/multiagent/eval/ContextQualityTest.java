package com.example.multiagent.eval;

import com.example.multiagent.rag.GraphRAGTool;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 1 — CONTEXT QUALITY
 * "Is the retrieved context actually useful for the LLM?"
 *
 * Failure modes caught:
 *   - Relationship labels dropped (just entity names, no edges)
 *   - Empty context from silent tool failure
 *   - Excessive duplication wasting LLM context window
 *   - Context too small (missing info) or too large (noise)
 *   - Community summaries replaced with placeholder text
 */
@SpringBootTest
class ContextQualityTest {

    @Autowired private GraphRAGTool graphRAGTool;

    @Test
    void contextIncludesRelationshipPaths() {
        var result = graphRAGTool.retrieve("What does Kubernetes use for state?");
        assertTrue(result.context().contains("-[USES]->")
                || result.context().contains("-[STORES]->"),
            "Context should include relationship types, not just entity names.\nGot: "
            + result.context().substring(0, Math.min(300, result.context().length())));
    }

    @Test
    void contextIsNeverEmptyForKnownEntities() {
        List<String> queries = List.of(
            "How does Kubernetes work?",
            "What is Kafka used for?",
            "How does GPT relate to Transformer?",
            "What does Prometheus monitor?"
        );
        for (String q : queries) {
            var result = graphRAGTool.retrieve(q);
            assertFalse(result.context().isBlank(),
                "Context empty for known query: " + q);
            assertTrue(result.context().length() > 50,
                "Context suspiciously short for '" + q + "': " + result.context().length() + " chars");
        }
    }

    @Test
    void communitySummariesAreSubstantive() {
        var result = graphRAGTool.retrieve("What are the main technology areas?");
        String ctx = result.context().toLowerCase();

        assertTrue(result.context().contains("Community:") || result.context().contains("Summary:"),
            "Broad query should return community summaries");
        assertTrue(ctx.contains("kubernetes") || ctx.contains("kafka")
                || ctx.contains("transformer") || ctx.contains("prometheus"),
            "Community summaries should name concrete technologies, got:\n" + result.context());
    }

    @Test
    void contextDoesNotHaveExcessiveDuplication() {
        var result = graphRAGTool.retrieve("How does Kubernetes handle state with etcd?");
        String ctx = result.context();

        long etcdHeaders = Arrays.stream(ctx.split("\n"))
            .filter(line -> line.trim().startsWith("### Entity: etcd")).count();
        assertTrue(etcdHeaders <= 1,
            "'etcd' appears as section header " + etcdHeaders + " times — should be deduplicated");
    }

    @Test
    void contextSizeInReasonableRange() {
        var result = graphRAGTool.retrieve("Kubernetes architecture");
        int len = result.context().length();

        assertTrue(len >= 100,
            "Context too small (" + len + " chars) — likely missing information");
        assertTrue(len <= 15000,
            "Context too large (" + len + " chars) — will waste LLM tokens with noise");
    }

    @Test
    void traversalContextShowsDepthInformation() {
        var result = graphRAGTool.retrieve("What does etcd store?");
        assertTrue(result.context().contains("depth:"),
            "Traversal context should include hop depth for traceability");
    }

    @Test
    void vectorFallbackShowsSimilarityScores() {
        var result = graphRAGTool.retrieve("distributed computing patterns");
        // Exploratory queries use vector search which should show scores
        if (result.context().contains("sim:")) {
            assertTrue(result.context().matches("(?s).*sim:0\\.\\d+.*"),
                "Similarity scores should be between 0 and 1");
        }
    }

    @Test
    void communityContextIncludesMembers() {
        var result = graphRAGTool.retrieve("Give me an overview of all technology themes");
        assertTrue(result.context().contains("Members:"),
            "Community context should list member entities");
    }
}
