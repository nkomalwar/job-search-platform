package com.nkomalwar.jobsearch.tracker.web;

import com.nkomalwar.jobsearch.tracker.service.AgentRunService;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentMetricsView;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentRunView;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * GraphQL read resolvers for agent-run telemetry — the observability read model that feeds
 * the M5 agent-activity screen (per-{@code jobKey} trace timeline, recent-runs feed, and the
 * per-agent metrics panel). Read-only; runs are written by the {@code agent.runs} listener.
 */
@Controller
public class AgentRunController {

    private final AgentRunService agentRuns;

    public AgentRunController(AgentRunService agentRuns) {
        this.agentRuns = agentRuns;
    }

    @QueryMapping
    public List<AgentRunView> agentRuns(@Argument String jobKey) {
        return agentRuns.timeline(jobKey);
    }

    @QueryMapping
    public List<AgentRunView> recentRuns(@Argument int limit) {
        return agentRuns.recentRuns(limit);
    }

    @QueryMapping
    public List<AgentMetricsView> agentMetrics() {
        return agentRuns.metrics();
    }
}
