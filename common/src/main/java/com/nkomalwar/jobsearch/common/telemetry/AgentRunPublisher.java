package com.nkomalwar.jobsearch.common.telemetry;

import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Shared across every agent: publishes {@link AgentRunEvent} telemetry to {@code agent.runs},
 * keyed by {@code jobKey} so a job's whole trace lands on one partition in order. Lives in
 * {@code common} so all four services emit identical telemetry rather than each rolling its own.
 *
 * <p>Registered as a bean via {@link TelemetryAutoConfiguration} (not component-scanned, since
 * {@code common} sits outside each agent's scan root). Telemetry publishing is best-effort: a
 * failure here is logged and swallowed so it can never fail the agent's actual work.</p>
 */
public class AgentRunPublisher {

    private static final Logger log = LoggerFactory.getLogger(AgentRunPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AgentRunPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(AgentRunEvent event) {
        try {
            kafkaTemplate.send(Topics.AGENT_RUNS, event.jobKey(), event);
        } catch (Exception e) {
            log.warn("[telemetry] failed to publish agent.run agent={} jobKey={}: {}",
                    event.agent(), event.jobKey(), e.toString());
        }
    }
}
