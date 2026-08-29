package com.nkomalwar.jobsearch.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Telemetry for a single unit of agent work on one opportunity — "discovery handled jobKey X
 * in 42ms", "analysis scored jobKey Y using 1,300 tokens on llama3.1:8b". Emitted by every
 * agent to {@code agent.runs} and persisted by the tracker into a read model that backs the
 * M5 agent-activity screen (per-{@code jobKey} trace timeline + per-agent token/cost metrics).
 *
 * <p>Deliberately separate from the sealed {@link JobSearchEvent} domain-flow hierarchy: this
 * is cross-cutting observability data, not a business milestone, and it rides its own topic so
 * a slow/failed telemetry consumer can never back-pressure the pipeline itself.</p>
 *
 * @param eventId          unique id for this telemetry record
 * @param jobKey           correlation id of the opportunity this work was for
 * @param agent            which agent produced it (e.g. {@code discovery}, {@code analysis})
 * @param phase            the logical step (e.g. {@code normalize}, {@code score}, {@code draft})
 * @param status           {@link Status#OK} or {@link Status#ERROR}
 * @param latencyMillis    wall-clock duration of the work
 * @param model            LLM model id if the work called a model, else {@code null}
 * @param promptTokens     prompt tokens if a model was called, else {@code null}
 * @param completionTokens completion tokens if a model was called, else {@code null}
 * @param detail           short human-readable note (score, error message, …), may be {@code null}
 * @param occurredAt       when the work completed
 */
public record AgentRunEvent(
        String eventId,
        String jobKey,
        String agent,
        String phase,
        Status status,
        long latencyMillis,
        String model,
        Integer promptTokens,
        Integer completionTokens,
        String detail,
        Instant occurredAt
) {

    public enum Status {
        OK,
        ERROR
    }

    /** A successful run with no LLM call (e.g. discovery normalization). */
    public static AgentRunEvent ok(String jobKey, String agent, String phase,
                                   long latencyMillis, String detail, Instant occurredAt) {
        return new AgentRunEvent(UUID.randomUUID().toString(), jobKey, agent, phase,
                Status.OK, latencyMillis, null, null, null, detail, occurredAt);
    }

    /** A successful run that called an LLM, carrying model + token usage for cost attribution. */
    public static AgentRunEvent okWithUsage(String jobKey, String agent, String phase,
                                            long latencyMillis, String model,
                                            Integer promptTokens, Integer completionTokens,
                                            String detail, Instant occurredAt) {
        return new AgentRunEvent(UUID.randomUUID().toString(), jobKey, agent, phase,
                Status.OK, latencyMillis, model, promptTokens, completionTokens, detail, occurredAt);
    }

    /** A failed run — captures how long it ran before failing and the error detail. */
    public static AgentRunEvent error(String jobKey, String agent, String phase,
                                      long latencyMillis, String detail, Instant occurredAt) {
        return new AgentRunEvent(UUID.randomUUID().toString(), jobKey, agent, phase,
                Status.ERROR, latencyMillis, null, null, null, detail, occurredAt);
    }

    public int totalTokens() {
        return (promptTokens == null ? 0 : promptTokens) + (completionTokens == null ? 0 : completionTokens);
    }
}
