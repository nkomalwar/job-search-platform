package com.nkomalwar.jobsearch.tracker.web.dto;

import com.nkomalwar.jobsearch.tracker.repository.AgentRunRepository.AgentMetricsRow;

/**
 * Per-agent rollup — run count, token totals, aggregate latency, and error count — for the
 * metrics panel on the M5 agent-activity screen. Complements the raw Prometheus metrics with
 * a query-friendly, UI-shaped view.
 */
public record AgentMetricsView(
        String agent,
        long runs,
        long promptTokens,
        long completionTokens,
        long totalTokens,
        long totalLatencyMillis,
        long avgLatencyMillis,
        long errors
) {

    public static AgentMetricsView from(AgentMetricsRow row) {
        long total = row.getPromptTokens() + row.getCompletionTokens();
        long avg = row.getRuns() == 0 ? 0 : row.getTotalLatencyMillis() / row.getRuns();
        return new AgentMetricsView(row.getAgent(), row.getRuns(), row.getPromptTokens(),
                row.getCompletionTokens(), total, row.getTotalLatencyMillis(), avg, row.getErrors());
    }
}
