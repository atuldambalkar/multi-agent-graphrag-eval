package com.example.multiagent.graph;

/** Edge: (from)-[relationType]->(to). Example: (Kubernetes)-[USES]->(etcd) */
public class GraphRelation {
    private final String from;
    private final String relationType;
    private final String to;

    public GraphRelation(String from, String relationType, String to) {
        this.from = from; this.relationType = relationType; this.to = to;
    }
    public String getFrom() { return from; }
    public String getRelationType() { return relationType; }
    public String getTo() { return to; }
    @Override public String toString() { return "(" + from + ")-[" + relationType + "]->(" + to + ")"; }
}
