package com.nkomalwar.jobsearch.networking.service;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;
import com.nkomalwar.jobsearch.common.event.OutreachDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.NetworkingWriter;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Drafts personalized outreach messages for a role's suggested leads and publishes
 * {@code outreach.drafted}.
 *
 * <p>No score gate here — the recruiter agent already only enriches promising roles, so any
 * {@code contacts.enriched} event is worth drafting outreach for. If a role arrived with no
 * leads, there's nothing to write and nothing is published. Depends only on the
 * {@link NetworkingWriter} port. Drafts are only ever suggestions for human review; nothing is
 * sent (human-in-the-loop, decision D3).</p>
 */
@Service
public class NetworkingService {

    private static final Logger log = LoggerFactory.getLogger(NetworkingService.class);

    private final NetworkingWriter writer;
    private final CandidateProfile profile;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentTelemetry telemetry;
    private final Clock clock;
    private final String model;

    public NetworkingService(NetworkingWriter writer,
                             CandidateProfile profile,
                             KafkaTemplate<String, Object> kafkaTemplate,
                             AgentTelemetry telemetry,
                             Clock clock,
                             @Value("${spring.ai.ollama.chat.options.model:fake}") String model) {
        this.writer = writer;
        this.profile = profile;
        this.kafkaTemplate = kafkaTemplate;
        this.telemetry = telemetry;
        this.clock = clock;
        this.model = model;
    }

    /**
     * Draft outreach for the given leads, if there are any.
     *
     * @return the published event, or empty if there were no leads to write to (skipped)
     */
    public Optional<OutreachDraftedEvent> draftOutreach(Job job, List<Contact> contacts) {
        if (contacts == null || contacts.isEmpty()) {
            log.info("[networking] no leads for jobKey={} — nothing to draft", job.jobKey());
            return Optional.empty();
        }

        // Instrument the drafting call: timing + Prometheus + token usage (real adapters only).
        NetworkingWriter.OutreachResult result = telemetry.recordLlm(
                job.jobKey(), "networking", "draft", model,
                () -> writer.draft(job, contacts, profile),
                this::lastUsage);
        List<OutreachMessage> messages = result.messages() == null ? List.of() : result.messages();
        OutreachDraftedEvent event = OutreachDraftedEvent.of(job.jobKey(), messages, Instant.now(clock));
        kafkaTemplate.send(Topics.OUTREACH_DRAFTED, event.jobKey(), event);
        log.info("[networking] published outreach.drafted jobKey={} ({} messages)",
                job.jobKey(), messages.size());
        return Optional.of(event);
    }

    /** Token usage of the last draft call, if the adapter tracks it (real providers do). */
    private Optional<LlmUsage> lastUsage() {
        return writer instanceof UsageAware aware ? aware.lastUsage() : Optional.empty();
    }
}
