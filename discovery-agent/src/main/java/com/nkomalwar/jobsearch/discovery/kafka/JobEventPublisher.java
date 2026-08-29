package com.nkomalwar.jobsearch.discovery.kafka;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.event.JobDiscoveredEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Publishes {@link JobDiscoveredEvent}s to {@code jobs.discovered}.
 *
 * <p>The message key is the {@code jobKey} so all events for one opportunity land on the
 * same partition, preserving per-opportunity ordering across the choreography.</p>
 */
@Component
public class JobEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(JobEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final Clock clock;

    public JobEventPublisher(KafkaTemplate<String, Object> kafkaTemplate, Clock clock) {
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    public void publishDiscovered(Job job) {
        JobDiscoveredEvent event = JobDiscoveredEvent.of(job, Instant.now(clock));
        kafkaTemplate.send(Topics.JOBS_DISCOVERED, event.jobKey(), event);
        log.info("[discovery] published jobs.discovered jobKey={} title='{}'", job.jobKey(), job.title());
    }
}
