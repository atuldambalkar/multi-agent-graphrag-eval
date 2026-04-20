# Multi-Agent Research Assistant v2.0 — with GraphRAG

A production-style PoC demonstrating **multi-agent architectures**, **Graph-based RAG**,
**community detection**, **supervisor pattern**, and **agent handoffs**.

## Architecture

```
User Query ──> SUPERVISOR (orchestrator)
                  │
     ┌────────────┼───────────────┐
     ▼            ▼               ▼
  PLANNER     RESEARCHER(s)    WRITER
  Decompose   GraphRAG+Web     Synthesise
  into Qs     (concurrent)     report
                  │
        ┌─────────┼──────────┐
        ▼         ▼          ▼
   Graph      Community    Vector       Web
   Traversal  Summaries   Similarity   Search
   (Neo4j)    (Louvain)   (Embeddings) (Tavily)
```

## GraphRAG — Three Retrieval Strategies

| Strategy | When | How | Example |
|---|---|---|---|
| **Graph Traversal** | Specific entity named | Extract entities → 1-2 hop traversal | "What does etcd store?" |
| **Community Search** | Broad/thematic question | Embed query → cosine vs community summaries | "What are the main tech themes?" |
| **Vector Similarity** | Fuzzy/exploratory | Embed query → cosine vs entity embeddings | "Something about scaling?" |

### Community Detection (Microsoft GraphRAG)
1. **Louvain algorithm** clusters entities by connection density
2. **LLM generates summaries** for each community offline
3. **Broad queries** search community summaries instead of individual entities
4. Solves the "no single chunk has the answer" problem

## Knowledge Graph (5 communities, 45+ entities, 50+ relations)

- **Container Orchestration**: Kubernetes, etcd, Pod, HPA, KEDA, kubelet...
- **Event-driven Microservices**: Kafka, Saga, CQRS, Circuit Breaker, Debezium...
- **ML/AI**: Transformer, GPT, BERT, LoRA, RAG Pipeline, MoE, Attention...
- **Observability**: Prometheus, Grafana, Jaeger, OpenTelemetry, Loki, ELK...
- **Security**: RBAC, OAuth2, Vault, Trivy, OPA, NetworkPolicy, mTLS...

## Project Structure

```
src/main/java/com/example/multiagent/
├── MultiAgentApplication.java
├── model/          AgentRole, AgentTask, TaskStatus, QuestionType, PipelineEvent
├── graph/          GraphEntity, GraphRelation, Community, InMemoryGraphStore
├── rag/            EmbeddingService, QuestionClassifier, GraphRAGTool, WebSearchTool
├── agent/          Agent (interface), PlannerAgent, ResearcherAgent, WriterAgent
├── queue/          SharedTaskQueue (role-partitioned BlockingQueue)
├── service/        SupervisorService (pipeline orchestrator)
├── config/         WebSocketConfig, AsyncConfig
└── controller/     PipelineController (REST + Thymeleaf)
```

## Running

```bash
cd multi-agent-graphrag
./mvnw spring-boot:run        # or: mvn spring-boot:run
# Open http://localhost:8080
```

## Interview Topics Covered

1. **Supervisor vs Peer-to-Peer** — central orchestrator vs GroupChat
2. **Shared Task Queue** — role-partitioned, decoupled, independently scalable
3. **Agent Handoff** — payload propagation, metadata lineage, quality gates
4. **Fan-out/Fan-in** — concurrent research via CompletableFuture, barrier before Writer
5. **Tool Use** — agents invoke tools (GraphRAG, WebSearch) based on question type
6. **GraphRAG vs Vector RAG** — connected knowledge vs similar chunks
7. **Community Detection** — Louvain, pre-computed summaries, hierarchical levels
8. **Hybrid Retrieval** — graph traversal + community + vector + web search

## Production Upgrades

| Component | PoC | Production |
|---|---|---|
| Graph DB | InMemoryGraphStore | Neo4j + Spring Data Neo4j |
| Community Detection | Simulated assignment | Neo4j GDS Louvain algorithm |
| Embeddings | 5-dim keyword mapping | OpenAI text-embedding-3 (1536-dim) |
| Vector Index | In-memory cosine scan | Neo4j native vector index / Pinecone |
| Web Search | Hardcoded responses | Tavily / Serper.dev / Bing API |
| Agent Logic | Deterministic simulation | LLM API calls (Claude / GPT) |
| Task Queue | BlockingQueue | Kafka / Redis Streams / SQS |
| Observability | Console logs | OpenTelemetry + Grafana |
