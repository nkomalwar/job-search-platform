package com.nkomalwar.jobsearch.tracker.domain;

import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A persisted unit of agent work — the read model behind the M5 agent-activity screen. Maps
 * to the {@code agent_run} table (Flyway V2). Append-only; deduped on {@code eventId} so
 * at-least-once redelivery of {@code agent.runs} never double-counts.
 */
@Entity
@Table(name = "agent_run")
public class AgentRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(name = "job_key", nullable = false)
    private String jobKey;

    @Column(nullable = false)
    private String agent;

    @Column(nullable = false)
    private String phase;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AgentRunEvent.Status status;

    @Column(name = "latency_millis", nullable = false)
    private long latencyMillis;

    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(columnDefinition = "text")
    private String detail;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AgentRunEntity() {
    }

    public static AgentRunEntity from(AgentRunEvent e) {
        AgentRunEntity entity = new AgentRunEntity();
        entity.eventId = e.eventId();
        entity.jobKey = e.jobKey();
        entity.agent = e.agent();
        entity.phase = e.phase();
        entity.status = e.status();
        entity.latencyMillis = e.latencyMillis();
        entity.model = e.model();
        entity.promptTokens = e.promptTokens();
        entity.completionTokens = e.completionTokens();
        entity.detail = e.detail();
        entity.occurredAt = e.occurredAt();
        return entity;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getJobKey() {
        return jobKey;
    }

    public String getAgent() {
        return agent;
    }

    public String getPhase() {
        return phase;
    }

    public AgentRunEvent.Status getStatus() {
        return status;
    }

    public long getLatencyMillis() {
        return latencyMillis;
    }

    public String getModel() {
        return model;
    }

    public Integer getPromptTokens() {
        return promptTokens;
    }

    public Integer getCompletionTokens() {
        return completionTokens;
    }

    public String getDetail() {
        return detail;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public int totalTokens() {
        return (promptTokens == null ? 0 : promptTokens) + (completionTokens == null ? 0 : completionTokens);
    }
}
