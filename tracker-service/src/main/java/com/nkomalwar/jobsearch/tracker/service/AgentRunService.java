package com.nkomalwar.jobsearch.tracker.service;

import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import com.nkomalwar.jobsearch.tracker.domain.AgentRunEntity;
import com.nkomalwar.jobsearch.tracker.repository.AgentRunRepository;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentMetricsView;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentRunView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Persists agent-run telemetry from {@code agent.runs}. Idempotent on {@code eventId} so
 * at-least-once redelivery never double-counts a run (which would skew the token/cost totals).
 */
@Service
public class AgentRunService {

    private static final Logger log = LoggerFactory.getLogger(AgentRunService.class);

    private final AgentRunRepository runs;

    public AgentRunService(AgentRunRepository runs) {
        this.runs = runs;
    }

    @Transactional
    public void ingest(AgentRunEvent event) {
        if (runs.existsByEventId(event.eventId())) {
            log.debug("[tracker] agent.run {} already persisted, skipping", event.eventId());
            return;
        }
        runs.save(AgentRunEntity.from(event));
        log.debug("[tracker] persisted agent.run agent={} phase={} jobKey={} latencyMs={} tokens={}",
                event.agent(), event.phase(), event.jobKey(), event.latencyMillis(), event.totalTokens());
    }

    /** Trace timeline for one opportunity — every agent step, oldest first. */
    @Transactional(readOnly = true)
    public List<AgentRunView> timeline(String jobKey) {
        return runs.findByJobKeyOrderByOccurredAtAsc(jobKey).stream()
                .map(AgentRunView::from)
                .toList();
    }

    /** Recent runs across all agents — the activity feed. */
    @Transactional(readOnly = true)
    public List<AgentRunView> recentRuns(int limit) {
        return runs.findAllByOrderByOccurredAtDesc(PageRequest.of(0, limit)).stream()
                .map(AgentRunView::from)
                .toList();
    }

    /** Per-agent rollup — token totals, latency, error count — for the metrics panel. */
    @Transactional(readOnly = true)
    public List<AgentMetricsView> metrics() {
        return runs.agentMetrics().stream()
                .map(AgentMetricsView::from)
                .toList();
    }
}
