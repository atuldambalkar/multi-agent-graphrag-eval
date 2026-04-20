package com.example.multiagent.agent;

import com.example.multiagent.model.AgentRole;
import com.example.multiagent.model.AgentTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import java.util.*;

/** Decomposes broad queries into 2-4 sub-questions. In production: LLM with structured output. */
@Component
public class PlannerAgent implements Agent {
    private static final Logger log = LoggerFactory.getLogger(PlannerAgent.class);
    @Override public AgentRole getRole() { return AgentRole.PLANNER; }
    @Override public String getSystemPrompt() { return "Decompose research topics into 2-4 focused sub-questions leveraging graph knowledge and web search."; }

    @Override public String execute(AgentTask task) throws Exception {
        log.info("Planner decomposing: {}", task.getPayload());
        Thread.sleep(500);
        String topic = task.getPayload().trim();
        List<String> qs = decompose(topic);
        StringJoiner sj = new StringJoiner("\n");
        for (String q : qs) sj.add("Q: " + q);
        return sj.toString();
    }
    private List<String> decompose(String topic) {
        String lc = topic.toLowerCase();
        if (lc.contains("kubernetes") || lc.contains("k8s")) return List.of(
            "What are the core components of Kubernetes architecture and how do they relate?",
            "How does Kubernetes handle service discovery, load balancing, and networking?",
            "What are the auto-scaling options in Kubernetes (HPA, VPA, KEDA)?",
            "What are the security best practices for Kubernetes deployments?");
        if (lc.contains("machine learning") || lc.contains("ml") || lc.contains("ai") || lc.contains("llm")) return List.of(
            "What are the main transformer architectures and how do they work?",
            "What are current trends in LLM fine-tuning (LoRA, RLHF)?",
            "How do RAG pipelines work and what role does GraphRAG play?");
        if (lc.contains("microservice")) return List.of(
            "What are the key design patterns for microservices (Saga, CQRS, Event Sourcing)?",
            "How do you handle distributed transactions and eventual consistency?",
            "What observability and monitoring tools are essential?");
        if (lc.contains("observab") || lc.contains("monitor")) return List.of(
            "What are the three pillars of observability and their tools?",
            "How does OpenTelemetry standardize observability?",
            "What are the best practices for distributed tracing?");
        if (lc.contains("security")) return List.of(
            "What are the core security mechanisms in cloud-native architectures?",
            "How do RBAC, OAuth2, and mTLS work together?",
            "What tools exist for image scanning and policy enforcement?");
        return List.of(
            "What is the definition and history of " + topic + "?",
            "What are the key components or principles of " + topic + "?",
            "What are the current trends and challenges in " + topic + "?",
            "What are practical applications of " + topic + "?");
    }
}
