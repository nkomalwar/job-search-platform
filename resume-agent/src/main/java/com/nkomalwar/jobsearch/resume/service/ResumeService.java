package com.nkomalwar.jobsearch.resume.service;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.event.ResumeDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.ResumeWriter;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Drafts a tailored resume + cover letter for a scored opportunity and publishes
 * {@code resume.drafted}.
 *
 * <p>Only jobs at or above the score threshold are drafted — this is where the pipeline
 * spends LLM effort on genuinely promising roles. Depends only on the {@link ResumeWriter}
 * port. Drafts are always {@code DRAFT}; nothing is ever sent (human-in-the-loop).</p>
 */
@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);

    private final ResumeWriter writer;
    private final CandidateProfile profile;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentTelemetry telemetry;
    private final Clock clock;
    private final int scoreThreshold;
    private final String model;

    public ResumeService(ResumeWriter writer,
                         CandidateProfile profile,
                         KafkaTemplate<String, Object> kafkaTemplate,
                         AgentTelemetry telemetry,
                         Clock clock,
                         @Value("${resume.score-threshold:70}") int scoreThreshold,
                         @Value("${spring.ai.ollama.chat.options.model:fake}") String model) {
        this.writer = writer;
        this.profile = profile;
        this.kafkaTemplate = kafkaTemplate;
        this.telemetry = telemetry;
        this.clock = clock;
        this.scoreThreshold = scoreThreshold;
        this.model = model;
    }

    /**
     * Draft for a job if it clears the threshold.
     *
     * @return the published event, or empty if the job was below threshold (skipped)
     */
    public Optional<ResumeDraftedEvent> draftIfEligible(Job job, AnalysisResult analysis) {
        int overall = analysis.overallScore();
        if (overall < scoreThreshold) {
            log.info("[resume] skipping jobKey={} — score {} < threshold {}",
                    job.jobKey(), overall, scoreThreshold);
            return Optional.empty();
        }

        // Instrument the drafting call: timing + Prometheus + token usage (real adapters only).
        ResumeWriter.ResumeDraft draft = telemetry.recordLlm(
                job.jobKey(), "resume", "draft", model,
                () -> writer.write(job, analysis, profile),
                this::lastUsage);
        ResumeDraftedEvent event = ResumeDraftedEvent.of(
                job.jobKey(), draft.resumeMarkdown(), draft.coverLetterMarkdown(), Instant.now(clock));
        kafkaTemplate.send(Topics.RESUME_DRAFTED, event.jobKey(), event);
        log.info("[resume] published resume.drafted jobKey={} (score {})", job.jobKey(), overall);
        return Optional.of(event);
    }

    /** Token usage of the last draft call, if the writer adapter tracks it (real providers do). */
    private Optional<LlmUsage> lastUsage() {
        return writer instanceof UsageAware aware ? aware.lastUsage() : Optional.empty();
    }
}
