package com.example.multiagent.eval;

import com.example.multiagent.graph.*;
import com.example.multiagent.graph.InMemoryGraphStore.SimilarityResult;
import com.example.multiagent.rag.*;
import com.example.multiagent.model.QuestionType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LAYER 1 — RETRIEVAL PRECISION
 * "Are the returned entities actually relevant?"
 *
 * Failure modes caught:
 *   - Traversal going too deep, pulling in unrelated entities
 *   - Cross-community edge leaking noise
 *   - Entity extraction matching wrong substrings
 *   - Embedding dimensions miscalibrated
 */
@SpringBootTest
class RetrievalPrecisionTest {

    @Autowired private GraphRAGTool graphRAGTool;
    @Autowired private InMemoryGraphStore graphStore;

    @Test
    void k8sQueryDoesNotReturnMLEntities() {
        var result = graphRAGTool.retrieve("What does Kubernetes use for storage?");
        List<String> noise = List.of("GPT", "BERT", "LoRA", "Transformer", "RLHF");
        for (String n : noise) {
            assertFalse(result.entitiesFound().contains(n),
                "Precision failure: '" + n + "' leaked into K8s query results");
        }
    }

    @Test
    void mlQueryDoesNotReturnSecurityEntities() {
        var result = graphRAGTool.retrieve("How does LoRA fine-tune GPT?");
        List<String> noise = List.of("RBAC", "Vault", "Trivy", "OPA", "NetworkPolicy");
        for (String n : noise) {
            assertFalse(result.entitiesFound().contains(n),
                "Precision failure: '" + n + "' leaked into ML query results");
        }
    }

    @Test
    void vectorSearchRanksSameDomainHigher() {
        EmbeddingService emb = new EmbeddingService();
        float[] queryVec = emb.embed("Kubernetes auto-scaling");
        List<SimilarityResult> results = graphStore.searchBySimilarity(queryVec, 10);

        List<String> top3 = results.stream().limit(3)
            .map(SimilarityResult::entityName).toList();
        List<String> k8s = List.of("Kubernetes", "HPA", "VPA", "KEDA", "Cluster Autoscaler",
            "kubelet", "kube-proxy", "Pod", "Service", "etcd");

        long k8sInTop3 = top3.stream().filter(k8s::contains).count();
        assertTrue(k8sInTop3 >= 2,
            "Top 3 should have >= 2 K8s entities, got: " + top3);
    }

    @Test
    void communitySearchIsFocused() {
        EmbeddingService emb = new EmbeddingService();
        float[] queryVec = emb.embed("observability and monitoring tools");
        List<Community> communities = graphStore.searchCommunitiesBySimilarity(queryVec, 5);

        assertEquals("Observability and monitoring", communities.get(0).getTitle(),
            "Top community should be Observability");

        List<String> top2 = communities.stream().limit(2).map(Community::getTitle).toList();
        assertFalse(top2.contains("Machine learning and LLMs"),
            "ML community shouldn't be top-2 for observability query");
    }

    @Test
    void traversalDoesNotCrossMoreThanOneCommunityBoundary() {
        var results = graphStore.traverse("Prometheus", 2);
        long uniqueCommunities = results.stream()
            .map(r -> graphStore.findEntity(r.target()))
            .filter(java.util.Optional::isPresent)
            .map(o -> o.get().getCommunityId())
            .distinct().count();

        assertTrue(uniqueCommunities <= 2,
            "2-hop traversal from Prometheus should stay in 1-2 communities, crossed " + uniqueCommunities);
    }
}
