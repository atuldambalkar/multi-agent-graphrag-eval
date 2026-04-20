package com.example.multiagent.agent;
import com.example.multiagent.model.AgentRole;
import com.example.multiagent.model.AgentTask;

/** Base contract. Maps to CrewAI Agent / AutoGen ConversableAgent. */
public interface Agent {
    AgentRole getRole();
    String getSystemPrompt();
    String execute(AgentTask task) throws Exception;
}
