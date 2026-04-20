package com.example.multiagent.eval;

import com.example.multiagent.service.PipelineEvaluator;
import com.example.multiagent.service.PipelineEvaluator.EvalResult;
import com.example.multiagent.service.SupervisorService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 5 — REGRESSION SUITE
 * Golden dataset of query + expected-behavior pairs.
 * Run on every PR / deploy to catch regressions.
 *
 * INTERVIEW TALKING POINT:
 *   Every production bug becomes a new test case.
 *   The golden dataset grows over time — it's a living
 *   specification of "what working correctly means."
 */
@SpringBootTest
class RegressionSuiteTest {

    @Autowired private SupervisorService supervisor;
    @Autowired private PipelineEvaluator evaluator;

    record GoldenCase(
        String query,
        List<String> requiredEntities,      // must be found
        List<String> expectedStrategies,    // retrieval strategies used
        double minScore                     // minimum overall quality score
    ) {}

    static final List<GoldenCase> GOLDEN_DATASET = List.of(
        new GoldenCase(
            "Kubernetes architecture",
            List.of("Kubernetes", "etcd"),
            List.of("SPECIFIC_ENTITY"),
            0.4
        ),
        new GoldenCase(
            "Tell me about all technology themes",
            List.of(),
            List.of("BROAD_THEMATIC"),
            0.3
        ),
        new GoldenCase(
            "How does Kafka work with Saga pattern?",
            List.of("Kafka", "Saga Pattern"),
            List.of("SPECIFIC_ENTITY"),
            0.4
        ),
        new GoldenCase(
            "Machine learning and LLM trends",
            List.of("Transformer"),
            List.of("SPECIFIC_ENTITY"),
            0.4
        ),
        new GoldenCase(
            "Observability and monitoring overview",
            List.of("Prometheus"),
            List.of(),  // any strategy is fine for this one
            0.3
        )
    );

    @ParameterizedTest
    @MethodSource("goldenDataset")
    @SuppressWarnings("unchecked")
    void regressionTest(GoldenCase tc) throws Exception {
        Map<String, Object> result = supervisor.runPipeline(tc.query).get();

        String report = (String) result.get("report");
        List<String> strategies = (List<String>) result.get("strategies");
        List<String> entities = (List<String>) result.get("entities");

        assertNotNull(report, "Report should not be null for: " + tc.query);
        assertFalse(report.startsWith("Error:"), "Pipeline failed for: " + tc.query + " — " + report);

        // 1. Required entities found
        for (String required : tc.requiredEntities) {
            assertTrue(entities.stream().anyMatch(e -> e.equalsIgnoreCase(required)),
                "Missing required entity '" + required + "' for query: " + tc.query +
                "\nFound entities: " + entities);
        }

        // 2. Expected retrieval strategies used
        for (String expected : tc.expectedStrategies) {
            assertTrue(strategies.contains(expected),
                "Expected strategy " + expected + " not used for: " + tc.query +
                "\nActual strategies: " + strategies);
        }

        // 3. Quality score above threshold
        EvalResult evalResult = evaluator.evaluate(tc.query, report, entities);

        assertTrue(evalResult.scores().get("overall") >= tc.minScore,
            String.format("Quality %.2f below %.2f for '%s'\nScores: %s",
                evalResult.scores().get("overall"), tc.minScore, tc.query,
                evalResult.scores()));
    }

    static Stream<GoldenCase> goldenDataset() {
        return GOLDEN_DATASET.stream();
    }
}
