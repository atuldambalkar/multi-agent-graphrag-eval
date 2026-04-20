package com.example.multiagent.rag;

import org.springframework.stereotype.Component;
import java.util.*;

/** Simulates embedding model. Production: OpenAI text-embedding-3 / Cohere embed-v3. */
@Component
public class EmbeddingService {
    private static final Map<String, float[]> V = Map.ofEntries(
        Map.entry("kubernetes",new float[]{.9f,.1f,0,.1f,.1f}), Map.entry("k8s",new float[]{.9f,.1f,0,.1f,.1f}),
        Map.entry("container",new float[]{.85f,.1f,0,.05f,.05f}), Map.entry("pod",new float[]{.88f,.05f,0,.05f,.02f}),
        Map.entry("scaling",new float[]{.7f,.2f,0,.1f,0}), Map.entry("etcd",new float[]{.85f,.05f,0,.05f,.05f}),
        Map.entry("microservice",new float[]{.2f,.9f,0,.1f,.05f}), Map.entry("kafka",new float[]{.1f,.9f,0,.05f,.05f}),
        Map.entry("saga",new float[]{.1f,.88f,0,.02f,.02f}), Map.entry("cqrs",new float[]{.1f,.85f,0,.05f,.05f}),
        Map.entry("event",new float[]{.1f,.8f,.05f,.05f,.05f}), Map.entry("gateway",new float[]{.15f,.8f,0,.05f,.1f}),
        Map.entry("machine learning",new float[]{0,.05f,.9f,.05f,.02f}), Map.entry("ml",new float[]{0,.05f,.9f,.05f,.02f}),
        Map.entry("transformer",new float[]{0,0,.95f,.03f,.02f}), Map.entry("llm",new float[]{.05f,.05f,.92f,.05f,.02f}),
        Map.entry("gpt",new float[]{0,0,.95f,.03f,.01f}), Map.entry("attention",new float[]{0,0,.93f,.04f,.02f}),
        Map.entry("embedding",new float[]{.05f,.05f,.85f,.05f,.02f}), Map.entry("rag",new float[]{.08f,.05f,.82f,.08f,.05f}),
        Map.entry("fine-tuning",new float[]{0,0,.88f,.05f,.02f}), Map.entry("lora",new float[]{0,0,.9f,.05f,.02f}),
        Map.entry("prometheus",new float[]{.1f,.05f,0,.9f,.05f}), Map.entry("grafana",new float[]{.08f,.05f,0,.88f,.05f}),
        Map.entry("observability",new float[]{.1f,.08f,0,.85f,.05f}), Map.entry("monitoring",new float[]{.1f,.08f,0,.85f,.05f}),
        Map.entry("tracing",new float[]{.08f,.08f,0,.86f,.05f}), Map.entry("security",new float[]{.15f,.05f,0,.05f,.9f}),
        Map.entry("rbac",new float[]{.2f,.05f,0,.05f,.88f}), Map.entry("oauth",new float[]{.1f,.08f,0,.02f,.85f}),
        Map.entry("vault",new float[]{.12f,.05f,0,.05f,.82f}), Map.entry("overview",new float[]{.2f,.2f,.2f,.2f,.2f}),
        Map.entry("theme",new float[]{.2f,.2f,.2f,.2f,.2f}), Map.entry("architecture",new float[]{.3f,.3f,.1f,.15f,.15f}),
        Map.entry("graph",new float[]{.08f,.05f,.82f,.08f,.05f}));

    public float[] embed(String text) {
        String lower = text.toLowerCase(); float[] r = new float[5]; int m = 0;
        for (var e : V.entrySet()) if (lower.contains(e.getKey())) { for (int i=0;i<5;i++) r[i]+=e.getValue()[i]; m++; }
        if (m > 0) for (int i=0;i<5;i++) r[i]/=m; else java.util.Arrays.fill(r, 0.2f);
        return r;
    }
    public List<String> extractEntities(String question) {
        String lower = question.toLowerCase(); List<String> found = new ArrayList<>();
        Map<String,String> kw = Map.ofEntries(
            Map.entry("kubernetes","Kubernetes"),Map.entry("k8s","Kubernetes"),Map.entry("etcd","etcd"),
            Map.entry("kafka","Kafka"),Map.entry("saga","Saga Pattern"),Map.entry("cqrs","CQRS"),
            Map.entry("gpt","GPT"),Map.entry("bert","BERT"),Map.entry("lora","LoRA"),
            Map.entry("rag","RAG Pipeline"),Map.entry("transformer","Transformer"),
            Map.entry("prometheus","Prometheus"),Map.entry("grafana","Grafana"),Map.entry("jaeger","Jaeger"),
            Map.entry("vault","Vault"),Map.entry("trivy","Trivy"),Map.entry("rbac","RBAC"),
            Map.entry("istio","Istio"),Map.entry("hpa","HPA"),Map.entry("gateway","API Gateway"),
            Map.entry("circuit breaker","Circuit Breaker"),Map.entry("opentelemetry","OpenTelemetry"),
            Map.entry("debezium","Debezium"));
        for (var e : kw.entrySet()) if (lower.contains(e.getKey())) found.add(e.getValue());
        return found;
    }
}
