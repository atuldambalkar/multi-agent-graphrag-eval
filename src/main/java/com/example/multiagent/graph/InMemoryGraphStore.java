package com.example.multiagent.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.*;

/**
 * In-memory graph DB simulating Neo4j for the PoC.
 * Production: replace with Neo4j + Spring Data Neo4j + GDS library.
 * Simulates: node/edge storage, multi-hop traversal, vector index, Louvain community detection.
 */
@Component
public class InMemoryGraphStore {
    private static final Logger log = LoggerFactory.getLogger(InMemoryGraphStore.class);
    private final Map<String, GraphEntity> entities = new ConcurrentHashMap<>();
    private final List<GraphRelation> relations = new ArrayList<>();
    private final Map<Integer, Community> communities = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        seedKnowledgeGraph();
        runCommunityDetection();
        generateCommunitySummaries();
        log.info("Graph ready: {} entities, {} relations, {} communities", entities.size(), relations.size(), communities.size());
    }

    public void addEntity(GraphEntity e) { entities.put(e.getName().toLowerCase(), e); }
    public void addRelation(GraphRelation r) { relations.add(r); }
    public Optional<GraphEntity> findEntity(String name) { return Optional.ofNullable(entities.get(name.toLowerCase())); }

    /** Graph traversal: find entities within N hops. Cypher: MATCH (e)-[r*1..N]-(c) */
    public List<TraversalResult> traverse(String entityName, int maxHops) {
        List<TraversalResult> results = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(entityName.toLowerCase());
        doTraverse(entityName, 0, maxHops, visited, results);
        return results;
    }
    private void doTraverse(String current, int depth, int max, Set<String> visited, List<TraversalResult> results) {
        if (depth >= max) return;
        for (GraphRelation rel : relations) {
            String neighbor = null; String dir = null;
            if (rel.getFrom().equalsIgnoreCase(current)) { neighbor = rel.getTo(); dir = "->"; }
            else if (rel.getTo().equalsIgnoreCase(current)) { neighbor = rel.getFrom(); dir = "<-"; }
            if (neighbor != null && visited.add(neighbor.toLowerCase())) {
                results.add(new TraversalResult(current, rel.getRelationType(), neighbor, dir, depth + 1));
                doTraverse(neighbor, depth + 1, max, visited, results);
            }
        }
    }

    /** Vector similarity search. Neo4j: CALL db.index.vector.queryNodes(...) */
    public List<SimilarityResult> searchBySimilarity(float[] query, int topK) {
        return entities.values().stream().filter(e -> e.getEmbedding() != null)
            .map(e -> new SimilarityResult(e.getName(), cosine(query, e.getEmbedding())))
            .sorted(Comparator.comparingDouble(SimilarityResult::score).reversed())
            .limit(topK).filter(r -> r.score() > 0.3).collect(Collectors.toList());
    }

    /** Search community summaries — core of Microsoft GraphRAG paper */
    public List<Community> searchCommunitiesBySimilarity(float[] query, int topK) {
        return communities.values().stream().filter(c -> c.getSummaryEmbedding() != null)
            .sorted((a, b) -> Double.compare(cosine(query, b.getSummaryEmbedding()), cosine(query, a.getSummaryEmbedding())))
            .limit(topK).collect(Collectors.toList());
    }

    public List<GraphEntity> getEntitiesInCommunity(int cid) { return entities.values().stream().filter(e -> e.getCommunityId() == cid).collect(Collectors.toList()); }
    public Collection<Community> getAllCommunities() { return communities.values(); }
    public Collection<GraphEntity> getAllEntities() { return entities.values(); }
    public List<GraphRelation> getAllRelations() { return Collections.unmodifiableList(relations); }
    public List<GraphRelation> getRelationsFor(String name) {
        return relations.stream().filter(r -> r.getFrom().equalsIgnoreCase(name) || r.getTo().equalsIgnoreCase(name)).collect(Collectors.toList());
    }

    // === COMMUNITY DETECTION (simulated Louvain) ===
    private void runCommunityDetection() {
        Map<String, Integer> map = Map.of("CONTAINER_ORCH", 0, "MICROSERVICES", 1, "ML_AI", 2, "OBSERVABILITY", 3, "SECURITY", 4);
        for (GraphEntity e : entities.values())
            e.setCommunityId(map.getOrDefault(e.getProperties().getOrDefault("domain", ""), 99));
    }

    private void generateCommunitySummaries() {
        Map<Integer, List<GraphEntity>> grouped = entities.values().stream().collect(Collectors.groupingBy(GraphEntity::getCommunityId));
        Map<Integer, String[]> meta = Map.of(
            0, new String[]{"Container orchestration", "Kubernetes ecosystem: etcd (state), Pods (compute), Services (discovery), HPA/VPA/KEDA (auto-scaling), kubelet/kube-proxy (node agents). Relationships: USES, MANAGES, RUNS, SCALES_WITH, DISCOVERED_BY."},
            1, new String[]{"Event-driven microservices", "Patterns: Kafka (streaming), Saga (distributed tx), CQRS (read/write split), Circuit Breaker (fault tolerance), API Gateway (routing), Outbox+Debezium (CDC). Relationships: ENABLES, COORDINATES, PROTECTS."},
            2, new String[]{"Machine learning and LLMs", "Transformer/GPT/BERT (architectures), LoRA/QLoRA/RLHF (fine-tuning), RAG Pipeline + Embedding Model + Vector Database (retrieval), MoE (scaling). Relationships: IS_A, FINE_TUNES, AUGMENTS, ENCODES_FOR."},
            3, new String[]{"Observability and monitoring", "Three pillars: Prometheus (metrics), Loki/ELK (logs), Jaeger (traces). OpenTelemetry standardizes. Grafana visualizes. Relationships: COLLECTS, VISUALIZES, TRACES, STANDARDIZES."},
            4, new String[]{"Security and compliance", "RBAC (access), OAuth2 (auth), Vault (secrets), Trivy (scanning), OPA (policy), NetworkPolicy (segmentation), mTLS via Istio (encryption). Relationships: CONTROLS, AUTHENTICATES, ENFORCES."});
        for (var entry : grouped.entrySet()) {
            int cid = entry.getKey();
            String[] m = meta.getOrDefault(cid, new String[]{"General", "Miscellaneous entities."});
            Community c = new Community(cid, 0);
            c.setTitle(m[0]); c.setSummary(m[1]);
            entry.getValue().forEach(e -> c.getMemberNames().add(e.getName()));
            c.setSummaryEmbedding(avgEmb(entry.getValue()));
            communities.put(cid, c);
        }
    }

    // === SEED DATA (simulates LLM entity extraction from documents) ===
    private void seedKnowledgeGraph() {
        // Community 0: Container Orchestration
        seed("Kubernetes","PLATFORM","CONTAINER_ORCH",new float[]{.9f,.1f,0,.2f,.1f});
        seed("etcd","DATABASE","CONTAINER_ORCH",new float[]{.85f,.05f,0,.15f,.1f});
        seed("Pod","CONCEPT","CONTAINER_ORCH",new float[]{.88f,.08f,0,.18f,.05f});
        seed("Service","CONCEPT","CONTAINER_ORCH",new float[]{.82f,.12f,0,.2f,.1f});
        seed("HPA","TOOL","CONTAINER_ORCH",new float[]{.87f,.07f,0,.3f,.05f});
        seed("VPA","TOOL","CONTAINER_ORCH",new float[]{.86f,.06f,0,.32f,.05f});
        seed("Ingress","CONCEPT","CONTAINER_ORCH",new float[]{.8f,.15f,0,.1f,.1f});
        seed("CoreDNS","TOOL","CONTAINER_ORCH",new float[]{.78f,.1f,0,.12f,.08f});
        seed("kubelet","COMPONENT","CONTAINER_ORCH",new float[]{.91f,.05f,0,.1f,.02f});
        seed("kube-proxy","COMPONENT","CONTAINER_ORCH",new float[]{.89f,.06f,0,.11f,.03f});
        seed("Cluster Autoscaler","TOOL","CONTAINER_ORCH",new float[]{.84f,.04f,0,.35f,.04f});
        seed("KEDA","TOOL","CONTAINER_ORCH",new float[]{.83f,.03f,0,.4f,.05f});
        seed("Cluster State","DATA","CONTAINER_ORCH",new float[]{.8f,.05f,0,.1f,.08f});
        rel("Kubernetes","USES","etcd"); rel("Kubernetes","RUNS","Pod"); rel("Kubernetes","EXPOSES_VIA","Service");
        rel("Kubernetes","SCALES_WITH","HPA"); rel("Kubernetes","SCALES_WITH","VPA");
        rel("Kubernetes","SCALES_WITH","Cluster Autoscaler"); rel("Kubernetes","SCALES_WITH","KEDA");
        rel("Service","DISCOVERED_BY","CoreDNS"); rel("Service","ROUTES_THROUGH","Ingress");
        rel("Pod","MANAGED_BY","kubelet"); rel("Pod","NETWORKED_BY","kube-proxy"); rel("etcd","STORES","Cluster State");
        // Community 1: Microservices
        seed("Kafka","PLATFORM","MICROSERVICES",new float[]{.2f,.9f,.05f,.1f,.05f});
        seed("Saga Pattern","PATTERN","MICROSERVICES",new float[]{.15f,.88f,.03f,.08f,.04f});
        seed("CQRS","PATTERN","MICROSERVICES",new float[]{.18f,.85f,.04f,.12f,.06f});
        seed("API Gateway","PATTERN","MICROSERVICES",new float[]{.2f,.82f,.05f,.1f,.1f});
        seed("Circuit Breaker","PATTERN","MICROSERVICES",new float[]{.12f,.86f,.02f,.15f,.08f});
        seed("Event Sourcing","PATTERN","MICROSERVICES",new float[]{.16f,.87f,.06f,.11f,.05f});
        seed("Outbox Pattern","PATTERN","MICROSERVICES",new float[]{.14f,.84f,.04f,.09f,.06f});
        seed("Debezium","TOOL","MICROSERVICES",new float[]{.18f,.83f,.03f,.1f,.07f});
        seed("Istio","PLATFORM","MICROSERVICES",new float[]{.3f,.7f,.02f,.08f,.15f});
        rel("Kafka","ENABLES","Event Sourcing"); rel("Kafka","ENABLES","CQRS");
        rel("Saga Pattern","COORDINATES","Kafka"); rel("Outbox Pattern","CAPTURED_BY","Debezium");
        rel("Debezium","STREAMS_TO","Kafka"); rel("API Gateway","ROUTES_TO","Service");
        rel("Circuit Breaker","PROTECTS","Service"); rel("Istio","MANAGES","Service");
        // Community 2: ML/AI
        seed("Transformer","ARCHITECTURE","ML_AI",new float[]{.05f,.05f,.92f,.1f,.02f});
        seed("GPT","MODEL","ML_AI",new float[]{.04f,.04f,.95f,.08f,.01f});
        seed("BERT","MODEL","ML_AI",new float[]{.06f,.06f,.9f,.12f,.03f});
        seed("LoRA","TECHNIQUE","ML_AI",new float[]{.03f,.03f,.88f,.15f,.02f});
        seed("QLoRA","TECHNIQUE","ML_AI",new float[]{.03f,.03f,.87f,.16f,.02f});
        seed("RLHF","TECHNIQUE","ML_AI",new float[]{.04f,.04f,.86f,.14f,.03f});
        seed("RAG Pipeline","PATTERN","ML_AI",new float[]{.1f,.08f,.8f,.2f,.05f});
        seed("Embedding Model","COMPONENT","ML_AI",new float[]{.08f,.06f,.82f,.22f,.04f});
        seed("Vector Database","TOOL","ML_AI",new float[]{.1f,.07f,.78f,.25f,.05f});
        seed("Attention","CONCEPT","ML_AI",new float[]{.05f,.05f,.93f,.08f,.02f});
        seed("MoE","ARCHITECTURE","ML_AI",new float[]{.04f,.04f,.89f,.12f,.02f});
        rel("Transformer","USES","Attention"); rel("GPT","IS_A","Transformer"); rel("BERT","IS_A","Transformer");
        rel("LoRA","FINE_TUNES","GPT"); rel("LoRA","FINE_TUNES","BERT"); rel("QLoRA","EXTENDS","LoRA");
        rel("RLHF","ALIGNS","GPT"); rel("RAG Pipeline","AUGMENTS","GPT");
        rel("RAG Pipeline","USES","Embedding Model"); rel("RAG Pipeline","QUERIES","Vector Database");
        rel("Embedding Model","ENCODES_FOR","Vector Database"); rel("MoE","EXTENDS","Transformer");
        // Community 3: Observability
        seed("Prometheus","TOOL","OBSERVABILITY",new float[]{.15f,.1f,.05f,.9f,.05f});
        seed("Grafana","TOOL","OBSERVABILITY",new float[]{.12f,.08f,.04f,.88f,.06f});
        seed("Jaeger","TOOL","OBSERVABILITY",new float[]{.1f,.1f,.03f,.86f,.04f});
        seed("OpenTelemetry","STANDARD","OBSERVABILITY",new float[]{.14f,.12f,.06f,.85f,.08f});
        seed("Loki","TOOL","OBSERVABILITY",new float[]{.11f,.09f,.04f,.87f,.05f});
        seed("ELK Stack","PLATFORM","OBSERVABILITY",new float[]{.13f,.1f,.05f,.84f,.06f});
        seed("Metrics","DATA","OBSERVABILITY",new float[]{.1f,.08f,.03f,.82f,.04f});
        seed("Logs","DATA","OBSERVABILITY",new float[]{.11f,.09f,.04f,.83f,.05f});
        seed("Distributed Calls","DATA","OBSERVABILITY",new float[]{.12f,.1f,.05f,.81f,.06f});
        rel("Prometheus","COLLECTS","Metrics"); rel("Grafana","VISUALIZES","Prometheus");
        rel("Grafana","VISUALIZES","Loki"); rel("Jaeger","TRACES","Distributed Calls");
        rel("OpenTelemetry","STANDARDIZES","Jaeger"); rel("OpenTelemetry","STANDARDIZES","Prometheus");
        rel("Loki","COLLECTS","Logs"); rel("ELK Stack","COLLECTS","Logs");
        // Community 4: Security
        seed("RBAC","CONCEPT","SECURITY",new float[]{.2f,.1f,.03f,.05f,.9f});
        seed("OAuth2","STANDARD","SECURITY",new float[]{.15f,.08f,.02f,.04f,.88f});
        seed("Vault","TOOL","SECURITY",new float[]{.18f,.06f,.04f,.06f,.85f});
        seed("Trivy","TOOL","SECURITY",new float[]{.16f,.07f,.03f,.05f,.86f});
        seed("OPA","TOOL","SECURITY",new float[]{.19f,.09f,.02f,.07f,.84f});
        seed("NetworkPolicy","CONCEPT","SECURITY",new float[]{.22f,.05f,.01f,.04f,.87f});
        seed("mTLS","CONCEPT","SECURITY",new float[]{.17f,.12f,.02f,.03f,.83f});
        seed("Secrets","DATA","SECURITY",new float[]{.14f,.05f,.02f,.04f,.82f});
        seed("Container Images","DATA","SECURITY",new float[]{.2f,.04f,.01f,.03f,.8f});
        seed("Policies","DATA","SECURITY",new float[]{.18f,.08f,.02f,.06f,.81f});
        rel("RBAC","CONTROLS","Kubernetes"); rel("OAuth2","AUTHENTICATES","API Gateway");
        rel("Vault","MANAGES","Secrets"); rel("Trivy","SCANS","Container Images");
        rel("OPA","ENFORCES","Policies"); rel("NetworkPolicy","RESTRICTS","Pod"); rel("mTLS","ENCRYPTS","Istio");
    }

    private void seed(String name, String type, String domain, float[] emb) {
        GraphEntity e = new GraphEntity(name, type); e.setEmbedding(emb); e.setSource("seed"); e.getProperties().put("domain", domain); addEntity(e);
    }
    private void rel(String from, String type, String to) { addRelation(new GraphRelation(from, type, to)); }
    private float cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return 0;
        float dot = 0, nA = 0, nB = 0;
        for (int i = 0; i < a.length; i++) { dot += a[i]*b[i]; nA += a[i]*a[i]; nB += b[i]*b[i]; }
        float d = (float)(Math.sqrt(nA) * Math.sqrt(nB)); return d == 0 ? 0 : dot / d;
    }
    private float[] avgEmb(List<GraphEntity> members) {
        float[] avg = new float[5]; int c = 0;
        for (GraphEntity m : members) if (m.getEmbedding() != null) { for (int i = 0; i < 5; i++) avg[i] += m.getEmbedding()[i]; c++; }
        if (c > 0) for (int i = 0; i < 5; i++) avg[i] /= c; return avg;
    }
    public record TraversalResult(String source, String relation, String target, String direction, int depth) {}
    public record SimilarityResult(String entityName, float score) {}
}
