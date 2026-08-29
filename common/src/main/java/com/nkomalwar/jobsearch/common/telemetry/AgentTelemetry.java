package com.nkomalwar.jobsearch.common.telemetry;

import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * One entry point every agent uses to instrument a unit of work. It does three things at once
 * so instrumentation stays consistent across services:
 * <ol>
 *   <li>times the work and records a Micrometer timer ({@code agent.run}) tagged by agent /
 *       phase / outcome — scraped by Prometheus for the per-agent dashboards;</li>
 *   <li>records a token counter ({@code agent.tokens}) when the work called an LLM;</li>
 *   <li>publishes an {@link AgentRunEvent} to {@code agent.runs} for the tracker's read model
 *       (the M5 agent-activity trace timeline + cost view).</li>
 * </ol>
 *
 * <p>Registered as a bean by {@link TelemetryAutoConfiguration}. The work is always run; if it
 * throws, an ERROR run is still recorded and published before the exception propagates.</p>
 */
public class AgentTelemetry {

    private final AgentRunPublisher publisher;
    private final MeterRegistry meters;
    private final Clock clock;

    public AgentTelemetry(AgentRunPublisher publisher, MeterRegistry meters, Clock clock) {
        this.publisher = publisher;
        this.meters = meters;
        this.clock = clock;
    }

    /** Record a non-LLM unit of work (e.g. discovery normalization) around the given action. */
    public <T> T record(String jobKey, String agent, String phase, Supplier<T> work) {
        return recordInternal(jobKey, agent, phase, work, null, null);
    }

    /**
     * Record an LLM unit of work: same timing + telemetry, plus token usage pulled from the
     * adapter after the call (via {@code usageSupplier}, typically {@code adapter::lastUsage}).
     * The model id is captured onto the run so cost can be attributed per model.
     */
    public <T> T recordLlm(String jobKey, String agent, String phase, String model,
                           Supplier<T> work, Supplier<Optional<LlmUsage>> usageSupplier) {
        return recordInternal(jobKey, agent, phase, work, model, usageSupplier);
    }

    private <T> T recordInternal(String jobKey, String agent, String phase, Supplier<T> work,
                                 String model, Supplier<Optional<LlmUsage>> usageSupplier) {
        long startNanos = System.nanoTime();
        try {
            T result = work.get();
            long millis = elapsedMillis(startNanos);
            timer(agent, phase, "ok").record(millis, java.util.concurrent.TimeUnit.MILLISECONDS);

            LlmUsage usage = usageSupplier == null ? null : usageSupplier.get().orElse(null);
            AgentRunEvent event;
            if (usage != null) {
                recordTokens(agent, model, usage);
                event = AgentRunEvent.okWithUsage(jobKey, agent, phase, millis, model,
                        usage.promptTokens(), usage.completionTokens(), null, Instant.now(clock));
            } else {
                event = AgentRunEvent.ok(jobKey, agent, phase, millis, null, Instant.now(clock));
            }
            publisher.publish(event);
            return result;
        } catch (RuntimeException e) {
            long millis = elapsedMillis(startNanos);
            timer(agent, phase, "error").record(millis, java.util.concurrent.TimeUnit.MILLISECONDS);
            publisher.publish(AgentRunEvent.error(jobKey, agent, phase, millis, e.toString(), Instant.now(clock)));
            throw e;
        }
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private Timer timer(String agent, String phase, String outcome) {
        return Timer.builder("agent.run")
                .description("Duration of one agent unit of work")
                .tag("agent", agent)
                .tag("phase", phase)
                .tag("outcome", outcome)
                .register(meters);
    }

    private void recordTokens(String agent, String model, LlmUsage usage) {
        meters.counter("agent.tokens", "agent", agent, "model", model == null ? "unknown" : model,
                "type", "prompt").increment(usage.promptTokens());
        meters.counter("agent.tokens", "agent", agent, "model", model == null ? "unknown" : model,
                "type", "completion").increment(usage.completionTokens());
    }
}
