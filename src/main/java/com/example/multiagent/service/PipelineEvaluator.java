package com.example.multiagent.service;

import org.springframework.stereotype.Component;
import java.util.*;

/**
 * LAYER 4 — PIPELINE EVALUATOR
 * Scores end-to-end output quality using four dimensions from the RAGAS framework.
 *
 * In production: replace heuristic scoring with LLM-as-judge calls.
 * The LLM grades faithfulness, relevancy, completeness, coherence
 * on a 0.0-1.0 scale with justification.
 *
 * INTERVIEW TALKING POINT:
 *   LLM-as-judge is the standard for evaluating generative outputs.
 *   Used by: RAGAS, DeepEval, LangSmith, Braintrust, Arize Phoenix.
 *   Key tradeoff: slower + costs money, but catches subtle quality issues
 *   that deterministic checks (Layers 1-3) miss.
 */
@Component
public class PipelineEvaluator {

    /**
     * Evaluate pipeline output quality.
     *
     * @param query             Original user query
     * @param report            Final generated report
     * @param retrievedEntities Entities found during retrieval
     * @return EvalResult with per-dimension scores and pass/fail
     */
    public EvalResult evaluate(String query, String report, List<String> retrievedEntities) {
        Map<String, Double> scores = new LinkedHashMap<>();

        // 1. Faithfulness: report should reference discovered entities
        if (!retrievedEntities.isEmpty()) {
            long mentioned = retrievedEntities.stream()
                .filter(e -> report.toLowerCase().contains(e.toLowerCase()))
                .count();
            scores.put("faithfulness", (double) mentioned / retrievedEntities.size());
        } else {
            scores.put("faithfulness", report.length() > 200 ? 0.5 : 0.0);
        }

        // 2. Relevancy: report should contain query keywords
        String[] queryWords = query.toLowerCase().split("\\s+");
        long significant = Arrays.stream(queryWords).filter(w -> w.length() > 3).count();
        long hits = Arrays.stream(queryWords)
            .filter(w -> w.length() > 3)
            .filter(w -> report.toLowerCase().contains(w))
            .count();
        scores.put("relevancy", significant == 0 ? 0.0 : (double) hits / significant);

        // 3. Completeness: expected sections present
        int sections = 0;
        if (report.contains("Executive Summary")) sections++;
        if (report.contains("Findings") || report.contains("Research:")) sections++;
        if (report.contains("Conclusion")) sections++;
        if (report.contains("Methodology")) sections++;
        scores.put("completeness", Math.min(1.0, sections / 3.0));

        // 4. Coherence: length and structure heuristic
        double coherence = Math.min(1.0, report.length() / 2000.0);
        if (report.contains("##")) coherence = Math.min(1.0, coherence + 0.2);
        scores.put("coherence", coherence);

        // Overall weighted score
        double overall = scores.get("faithfulness") * 0.3
                        + scores.get("relevancy") * 0.3
                        + scores.get("completeness") * 0.2
                        + scores.get("coherence") * 0.2;
        scores.put("overall", Math.round(overall * 100) / 100.0);

        return new EvalResult(query, scores, overall >= 0.5);
    }

    public record EvalResult(
        String query,
        Map<String, Double> scores,
        boolean passed
    ) {}
}
