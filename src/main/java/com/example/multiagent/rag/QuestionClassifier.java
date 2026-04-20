package com.example.multiagent.rag;

import com.example.multiagent.model.QuestionType;
import org.springframework.stereotype.Component;
import java.util.List;

/** Routes questions to optimal GraphRAG strategy. Production: LLM classifier. */
@Component
public class QuestionClassifier {
    private static final List<String> BROAD = List.of("overview","summary","themes","main","all","what are the",
        "tell me about","describe the","categories","areas","domains","broadly","generally","overall",
        "landscape","compare","differences between","trends");
    private static final List<String> ENTITIES = List.of("kubernetes","k8s","etcd","kafka","saga","cqrs","gpt",
        "bert","lora","qlora","rlhf","rag","prometheus","grafana","jaeger","vault","trivy","rbac","istio",
        "hpa","vpa","opentelemetry","debezium","circuit breaker","api gateway","keda","transformer","attention","moe");

    public QuestionType classify(String question) {
        String lower = question.toLowerCase();
        boolean isBroad = BROAD.stream().anyMatch(lower::contains);
        boolean hasEntity = ENTITIES.stream().anyMatch(lower::contains);
        if (hasEntity && !isBroad) return QuestionType.SPECIFIC_ENTITY;
        if (isBroad) return QuestionType.BROAD_THEMATIC;
        return QuestionType.EXPLORATORY;
    }
}
