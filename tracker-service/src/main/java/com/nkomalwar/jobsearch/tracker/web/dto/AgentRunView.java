package com.nkomalwar.jobsearch.tracker.web.dto;

import com.nkomalwar.jobsearch.tracker.domain.AgentRunEntity;

import java.time.Instant;

/**
 * A single unit of agent work as the API exposes it — one row of the agent-activity feed
 * and the per-{@code jobKey} trace timeline (discovered → analyzed → drafted) on the M5
 * observability screen.
 */
public record AgentRunView(
        Long id,
        String jobKey,
        String agent,
        String phase,
        String status,
        long latencyMillis,
        String model,
        Integer promptTokens,
        Integer completionTokens,
        int totalTokens,
        String detail,
        Instant occurredAt
) {

    public static AgentRunView from(AgentRunEntity e) {
        return new AgentRunView(e.getId(), e.getJobKey(), e.getAgent(), e.getPhase(),
                e.getStatus().name(), e.getLatencyMillis(), e.getModel(),
                e.getPromptTokens(), e.getCompletionTokens(), e.totalTokens(),
                e.getDetail(), e.getOccurredAt());
    }
}
