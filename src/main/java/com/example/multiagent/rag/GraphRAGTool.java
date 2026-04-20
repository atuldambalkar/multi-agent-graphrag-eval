package com.example.multiagent.rag;

import com.example.multiagent.graph.*;
import com.example.multiagent.graph.InMemoryGraphStore.*;
import com.example.multiagent.model.QuestionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.stream.*;

/**
 * GRAPH RAG TOOL — Hybrid Retrieval Engine.
 * Three strategies: GRAPH TRAVERSAL (specific entities), COMMUNITY SEARCH (broad themes), VECTOR SIMILARITY (fuzzy).
 *
 * INTERVIEW TALKING POINTS:
 *   - Vector RAG finds SIMILAR chunks; GraphRAG finds CONNECTED knowledge
 *   - Community detection (Microsoft GraphRAG paper) solves "no single chunk has the answer"
 *   - Hybrid approach: graph traversal=precision, community=breadth, vector=recall
 *   - Production: Neo4j + GDS + vector index, OpenAI embeddings, LLM synthesis
 */
@Component
public class GraphRAGTool {
    private static final Logger log = LoggerFactory.getLogger(GraphRAGTool.class);
    private final InMemoryGraphStore graphStore;
    private final EmbeddingService embeddingService;
    private final QuestionClassifier classifier;

    public GraphRAGTool(InMemoryGraphStore g, EmbeddingService e, QuestionClassifier c) {
        this.graphStore = g; this.embeddingService = e; this.classifier = c;
    }

    public RetrievalResult retrieve(String question) {
        QuestionType type = classifier.classify(question);
        log.info("GraphRAG | type={} | q={}", type, question);
        return switch (type) {
            case SPECIFIC_ENTITY -> retrieveByTraversal(question);
            case BROAD_THEMATIC  -> retrieveByCommunity(question);
            case EXPLORATORY     -> retrieveByVector(question);
        };
    }

    /** Strategy 1: Extract entities, traverse 1-2 hops. Cypher: MATCH (e)-[r*1..2]-(c) */
    private RetrievalResult retrieveByTraversal(String question) {
        List<String> entities = embeddingService.extractEntities(question);
        StringBuilder ctx = new StringBuilder();
        Set<String> seen = new HashSet<>();
        for (String name : entities) {
            ctx.append("### Entity: ").append(name).append("\n");
            for (TraversalResult tr : graphStore.traverse(name, 2)) {
                String key = tr.source() + tr.relation() + tr.target();
                if (seen.add(key)) ctx.append("  ").append(tr.source()).append(" -[").append(tr.relation()).append("]-> ").append(tr.target()).append(" (depth:").append(tr.depth()).append(")\n");
            }
            ctx.append("\n");
        }
        // Vector fallback for additional context
        float[] emb = embeddingService.embed(question);
        for (SimilarityResult sr : graphStore.searchBySimilarity(emb, 3))
            if (entities.stream().noneMatch(e -> e.equalsIgnoreCase(sr.entityName())))
                ctx.append("  [vector] ").append(sr.entityName()).append(" (sim:").append(String.format("%.2f", sr.score())).append(")\n");
        return new RetrievalResult(QuestionType.SPECIFIC_ENTITY, ctx.toString(), entities);
    }

    /** Strategy 2: Search pre-computed community summaries for broad/thematic queries. */
    private RetrievalResult retrieveByCommunity(String question) {
        float[] emb = embeddingService.embed(question);
        List<Community> comms = graphStore.searchCommunitiesBySimilarity(emb, 3);
        StringBuilder ctx = new StringBuilder();
        List<String> allEntities = new ArrayList<>();
        for (Community c : comms) {
            ctx.append("### Community: ").append(c.getTitle()).append("\n");
            ctx.append("Summary: ").append(c.getSummary()).append("\n");
            ctx.append("Members: ").append(String.join(", ", c.getMemberNames())).append("\n");
            for (String member : c.getMemberNames().stream().limit(4).collect(Collectors.toList()))
                for (GraphRelation r : graphStore.getRelationsFor(member).stream().limit(2).collect(Collectors.toList()))
                    ctx.append("  ").append(r).append("\n");
            ctx.append("\n");
            allEntities.addAll(c.getMemberNames());
        }
        return new RetrievalResult(QuestionType.BROAD_THEMATIC, ctx.toString(), allEntities);
    }

    /** Strategy 3: Pure vector similarity for fuzzy queries. */
    private RetrievalResult retrieveByVector(String question) {
        float[] emb = embeddingService.embed(question);
        List<SimilarityResult> results = graphStore.searchBySimilarity(emb, 5);
        StringBuilder ctx = new StringBuilder();
        List<String> found = new ArrayList<>();
        for (SimilarityResult sr : results) {
            ctx.append("### ").append(sr.entityName()).append(" (sim:").append(String.format("%.2f", sr.score())).append(")\n");
            found.add(sr.entityName());
            for (TraversalResult tr : graphStore.traverse(sr.entityName(), 1))
                ctx.append("  ").append(tr.source()).append(" -[").append(tr.relation()).append("]-> ").append(tr.target()).append("\n");
            ctx.append("\n");
        }
        List<Community> comms = graphStore.searchCommunitiesBySimilarity(emb, 1);
        if (!comms.isEmpty()) { ctx.append("### Related theme: ").append(comms.get(0).getTitle()).append("\n").append(comms.get(0).getSummary()).append("\n"); }
        return new RetrievalResult(QuestionType.EXPLORATORY, ctx.toString(), found);
    }

    public record RetrievalResult(QuestionType strategyUsed, String context, List<String> entitiesFound) {}
}
