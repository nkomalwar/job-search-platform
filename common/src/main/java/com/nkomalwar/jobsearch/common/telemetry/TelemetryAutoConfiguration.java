package com.nkomalwar.jobsearch.common.telemetry;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;

/**
 * Auto-registers the shared {@link AgentRunPublisher} in any service that has a
 * {@link KafkaTemplate} on its context. Referenced from
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * so agents get it for free just by depending on {@code common} — no component-scan changes,
 * since this package sits outside each agent's base package.
 */
@Configuration
@AutoConfigureAfter(KafkaAutoConfiguration.class)
public class TelemetryAutoConfiguration {

    @Bean
    @ConditionalOnBean(KafkaTemplate.class)
    @ConditionalOnMissingBean
    public AgentRunPublisher agentRunPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        return new AgentRunPublisher(kafkaTemplate);
    }

    /**
     * The instrumentation entry point every agent injects. Needs a {@link MeterRegistry}
     * (always present via actuator) and a {@link Clock} — agents already define a UTC clock
     * bean, so reuse it if present, else fall back to system UTC.
     */
    @Bean
    @ConditionalOnBean({AgentRunPublisher.class, MeterRegistry.class})
    @ConditionalOnMissingBean
    public AgentTelemetry agentTelemetry(AgentRunPublisher publisher, MeterRegistry meters,
                                         org.springframework.beans.factory.ObjectProvider<Clock> clock) {
        return new AgentTelemetry(publisher, meters, clock.getIfAvailable(Clock::systemUTC));
    }
}
