package com.nkomalwar.jobsearch.tracker.repository;

import com.nkomalwar.jobsearch.tracker.domain.AgentRunEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AgentRunRepository extends JpaRepository<AgentRunEntity, Long> {

    boolean existsByEventId(String eventId);

    /** Trace timeline for one opportunity — every agent step, oldest first. */
    List<AgentRunEntity> findByJobKeyOrderByOccurredAtAsc(String jobKey);

    /** Recent runs across all agents — the activity feed. */
    List<AgentRunEntity> findAllByOrderByOccurredAtDesc(Pageable pageable);

    /** Per-agent rollup: run count, total tokens, total latency. Backs the metrics panel. */
    @Query("""
            select r.agent as agent,
                   count(r) as runs,
                   coalesce(sum(r.promptTokens), 0) as promptTokens,
                   coalesce(sum(r.completionTokens), 0) as completionTokens,
                   coalesce(sum(r.latencyMillis), 0) as totalLatencyMillis,
                   sum(case when r.status = com.nkomalwar.jobsearch.common.event.AgentRunEvent.Status.ERROR then 1 else 0 end) as errors
            from AgentRunEntity r
            group by r.agent
            order by r.agent
            """)
    List<AgentMetricsRow> agentMetrics();

    /** Projection for the per-agent rollup query. */
    interface AgentMetricsRow {
        String getAgent();
        long getRuns();
        long getPromptTokens();
        long getCompletionTokens();
        long getTotalLatencyMillis();
        long getErrors();
    }
}
