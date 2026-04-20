package com.example.multiagent.graph;
import java.util.*;

/** Node in the knowledge graph. In production: Neo4j Node with label Entity. */
public class GraphEntity {
    private final String name;
    private final String type;
    private float[] embedding;
    private int communityId = -1;
    private String source;
    private final Map<String, String> properties = new LinkedHashMap<>();

    public GraphEntity(String name, String type) { this.name = name; this.type = type; }
    public String getName() { return name; }
    public String getType() { return type; }
    public float[] getEmbedding() { return embedding; }
    public void setEmbedding(float[] e) { this.embedding = e; }
    public int getCommunityId() { return communityId; }
    public void setCommunityId(int c) { this.communityId = c; }
    public String getSource() { return source; }
    public void setSource(String s) { this.source = s; }
    public Map<String, String> getProperties() { return properties; }
    @Override public boolean equals(Object o) { return this == o || (o instanceof GraphEntity g && name.equalsIgnoreCase(g.name)); }
    @Override public int hashCode() { return name.toLowerCase().hashCode(); }
    @Override public String toString() { return "(" + name + ":" + type + ")"; }
}
