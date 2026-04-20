package com.example.multiagent.controller;

import com.example.multiagent.graph.InMemoryGraphStore;
import com.example.multiagent.model.AgentTask;
import com.example.multiagent.service.SupervisorService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Controller
public class PipelineController {
    private final SupervisorService supervisor;
    private final InMemoryGraphStore graphStore;

    public PipelineController(SupervisorService s, InMemoryGraphStore g) { this.supervisor = s; this.graphStore = g; }

    @GetMapping("/") public String index() { return "index"; }

    @PostMapping("/api/research") @ResponseBody
    public CompletableFuture<ResponseEntity<Map<String, Object>>> research(@RequestBody Map<String, String> body) {
        String query = body.getOrDefault("query", "").trim();
        if (query.isEmpty()) return CompletableFuture.completedFuture(ResponseEntity.badRequest().body(Map.of("error", "query required")));
        return supervisor.runPipeline(query).thenApply(ResponseEntity::ok);
    }

    @GetMapping("/api/tasks") @ResponseBody public List<AgentTask> tasks() { return supervisor.getTaskHistory(); }

    @GetMapping("/api/graph/stats") @ResponseBody
    public Map<String, Object> graphStats() {
        return Map.of("entities", graphStore.getAllEntities().size(), "relations", graphStore.getAllRelations().size(),
            "communities", graphStore.getAllCommunities().stream().map(c -> Map.of("id", c.getId(), "title", c.getTitle(),
                "members", c.getMemberNames().size(), "summary", c.getSummary())).toList());
    }
}
