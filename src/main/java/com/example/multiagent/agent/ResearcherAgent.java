package com.example.multiagent.agent;

import com.example.multiagent.model.AgentRole;
import com.example.multiagent.model.AgentTask;
import com.example.multiagent.rag.GraphRAGTool;
import com.example.multiagent.rag.GraphRAGTool.RetrievalResult;
import com.example.multiagent.rag.WebSearchTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Researcher with GraphRAG + Web Search tools.
 * INTERVIEW: Tool-use pattern — agent decides which tools to invoke.
 * GraphRAG: graph traversal (specific), community summaries (broad), vector (fuzzy).
 * Web search: recent information from external sources.
 * Production: both results fed into LLM for synthesis.
 */
@Component
public class ResearcherAgent implements Agent {
    private static final Logger log = LoggerFactory.getLogger(ResearcherAgent.class);
    private final GraphRAGTool graphRAGTool;
    private final WebSearchTool webSearchTool;

    public ResearcherAgent(GraphRAGTool g, WebSearchTool w) { this.graphRAGTool = g; this.webSearchTool = w; }
    @Override public AgentRole getRole() { return AgentRole.RESEARCHER; }
    @Override public String getSystemPrompt() { return "Research analyst with GraphRAG (knowledge graph) and Web Search tools. Synthesise both sources."; }

    @Override public String execute(AgentTask task) throws Exception {
        String question = task.getPayload().trim();
        log.info("Researcher: {}", question);
        RetrievalResult graphResult = graphRAGTool.retrieve(question);
        String webResult = webSearchTool.search(question);

        StringBuilder answer = new StringBuilder();
        answer.append("## Research: ").append(question).append("\n");
        answer.append("**Strategy:** ").append(graphResult.strategyUsed()).append("\n\n");
        if (!graphResult.context().isBlank()) answer.append("### Knowledge Graph\n").append(graphResult.context()).append("\n");
        if (!webResult.isBlank()) answer.append("### Web Search\n").append(webResult).append("\n\n");

        if (!graphResult.entitiesFound().isEmpty()) {
            task.getMetadata().put("entities_found", String.join(", ", graphResult.entitiesFound()));
            task.getMetadata().put("retrieval_strategy", graphResult.strategyUsed().name());
        }
        return answer.toString();
    }
}
