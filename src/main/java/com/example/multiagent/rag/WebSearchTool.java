package com.example.multiagent.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.Map;

/** Simulated web search. Production: Tavily, Serper.dev, or Bing API. */
@Component
public class WebSearchTool {
    private static final Logger log = LoggerFactory.getLogger(WebSearchTool.class);
    private static final Map<String, String> RESULTS = Map.of(
        "kubernetes", "Web: K8s 1.30 added CEL admission policies, sidecar containers. Gateway API GA. eBPF networking (Cilium) is default. Source: kubernetes.io",
        "microservice", "Web: Industry shifting to 'macro-services'. Platform engineering with Backstage gaining adoption. gRPC replacing REST internally. Source: martinfowler.com",
        "machine learning", "Web: MoE dominant LLM pattern. Speculative decoding 2-3x faster. On-device LLMs (MLX, Gemma). GraphRAG gaining enterprise adoption. Source: arxiv.org",
        "transformer", "Web: State Space Models (Mamba) challenging transformers. Ring Attention pushing 1M+ context. KV-cache compression reducing memory 4x. Source: arxiv.org",
        "observability", "Web: OpenTelemetry is CNCF's 2nd most active project. eBPF-based zero-instrumentation tracing. AI-powered AIOps with LLMs. Source: opentelemetry.io",
        "security", "Web: Zero-trust architecture becoming default. Supply chain security (SLSA, Sigstore) required. SBOMs mandated for government software. Source: cncf.io",
        "graph", "Web: GraphRAG paper shows 2-3x improvement over vector RAG. Neo4j 5.x added native vector index. LLM-powered entity extraction automating graph construction. Source: microsoft.com/research");

    public String search(String query) throws InterruptedException {
        log.info("Web search: {}", query);
        Thread.sleep(400);
        String lower = query.toLowerCase();
        return RESULTS.entrySet().stream().filter(e -> lower.contains(e.getKey()))
            .map(Map.Entry::getValue).findFirst().orElse("Web: General information about " + query);
    }
}
