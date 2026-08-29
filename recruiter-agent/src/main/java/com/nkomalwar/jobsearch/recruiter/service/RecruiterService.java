package com.nkomalwar.jobsearch.recruiter.service;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.event.ContactsEnrichedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.RecruiterEnricher;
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
 * Suggests recruiter / hiring-manager leads for a scored opportunity and publishes
 * {@code contacts.enriched}.
 *
 * <p>Only jobs at or above the score threshold are enriched — the pipeline spends effort
 * finding contacts only for genuinely promising roles (same gate as the resume agent, so a
 * role that's worth a resume is worth an outreach lead). Depends only on the
 * {@link RecruiterEnricher} port. Leads are only ever suggestions for human review; nothing is
 * contacted (human-in-the-loop, decision D3).</p>
 */
@Service
public class RecruiterService {

    private static final Logger log = LoggerFactory.getLogger(RecruiterService.class);

    private final RecruiterEnricher enricher;
    private final CandidateProfile profile;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentTelemetry telemetry;
    private final Clock clock;
    private final int scoreThreshold;
    private final String model;

    public RecruiterService(RecruiterEnricher enricher,
                            CandidateProfile profile,
                            KafkaTemplate<String, Object> kafkaTemplate,
                            AgentTelemetry telemetry,
                            Clock clock,
                            @Value("${recruiter.score-threshold:70}") int scoreThreshold,
                            @Value("${spring.ai.ollama.chat.options.model:fake}") String model) {
        this.enricher = enricher;
        this.profile = profile;
        this.kafkaTemplate = kafkaTemplate;
        this.telemetry = telemetry;
        this.clock = clock;
        this.scoreThreshold = scoreThreshold;
        this.model = model;
    }

    /**
     * Suggest leads for a job if it clears the threshold.
     *
     * @return the published event, or empty if the job was below threshold (skipped)
     */
    public Optional<ContactsEnrichedEvent> enrichIfEligible(Job job, AnalysisResult analysis) {
        int overall = analysis.overallScore();
        if (overall < scoreThreshold) {
            log.info("[recruiter] skipping jobKey={} — score {} < threshold {}",
                    job.jobKey(), overall, scoreThreshold);
            return Optional.empty();
        }

        // Instrument the enrichment call: timing + Prometheus + token usage (real adapters only).
        RecruiterEnricher.EnrichmentResult result = telemetry.recordLlm(
                job.jobKey(), "recruiter", "enrich", model,
                () -> enricher.enrich(job, analysis, profile),
                this::lastUsage);
        List<Contact> contacts = result.contacts() == null ? List.of() : result.contacts();
        ContactsEnrichedEvent event = ContactsEnrichedEvent.of(job, contacts, Instant.now(clock));
        kafkaTemplate.send(Topics.CONTACTS_ENRICHED, event.jobKey(), event);
        log.info("[recruiter] published contacts.enriched jobKey={} ({} leads)",
                job.jobKey(), contacts.size());
        return Optional.of(event);
    }

    /** Token usage of the last enrich call, if the adapter tracks it (real providers do). */
    private Optional<LlmUsage> lastUsage() {
        return enricher instanceof UsageAware aware ? aware.lastUsage() : Optional.empty();
    }
}
