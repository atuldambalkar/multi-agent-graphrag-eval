package com.example.multiagent.graph;
import java.util.*;

/**
 * Cluster of densely-connected entities found by Louvain community detection.
 * Each community has an LLM-generated thematic summary for broad-question retrieval.
 */
public class Community {
    private final int id;
    private final int level;
    private String title;
    private String summary;
    private final List<String> memberNames = new ArrayList<>();
    private float[] summaryEmbedding;

    public Community(int id, int level) { this.id = id; this.level = level; }
    public int getId() { return id; }
    public int getLevel() { return level; }
    public String getTitle() { return title; }
    public void setTitle(String t) { this.title = t; }
    public String getSummary() { return summary; }
    public void setSummary(String s) { this.summary = s; }
    public List<String> getMemberNames() { return memberNames; }
    public float[] getSummaryEmbedding() { return summaryEmbedding; }
    public void setSummaryEmbedding(float[] e) { this.summaryEmbedding = e; }
}
