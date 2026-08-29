package com.nkomalwar.jobsearch.analysis.service;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmAnalyst;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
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
 * Scores a discovered job and, if it clears the configured threshold, publishes it for
 * resume drafting.
 *
 * <p>Depends only on the {@link LlmAnalyst} port — it has no idea whether the fake, Ollama,
 * or a hosted model is behind it. The score threshold implements the "only draft for
 * genuinely promising roles" rule; jobs below it are still analyzed (and the analysis is
 * emitted for the tracker) but not forwarded to resume drafting.</p>
 */
@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final LlmAnalyst analyst;
    private final CandidateProfile profile;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentTelemetry telemetry;
    private final Clock clock;
    private final int scoreThreshold;
    private final String model;

    public AnalysisService(LlmAnalyst analyst,
                           CandidateProfile profile,
                           KafkaTemplate<String, Object> kafkaTemplate,
                           AgentTelemetry telemetry,
                           Clock clock,
                           @Value("${analysis.score-threshold:70}") int scoreThreshold,
                           @Value("${spring.ai.ollama.chat.options.model:fake}") String model) {
        this.analyst = analyst;
        this.profile = profile;
        this.kafkaTemplate = kafkaTemplate;
        this.telemetry = telemetry;
        this.clock = clock;
        this.scoreThreshold = scoreThreshold;
        this.model = model;
    }

    /**
     * Analyze one job and publish {@code jobs.analyzed}.
     *
     * @return the analysis result (also returned so callers/tests can inspect it)
     */
    public AnalysisResult analyzeAndPublish(Job job) {
        // Instrument the scoring call: timing + Prometheus, plus token usage if the analyst is
        // a real (provider-backed) adapter. The fake adapter reports no usage → a plain OK run.
        AnalysisResult analysis = telemetry.recordLlm(
                job.jobKey(), "analysis", "score", model,
                () -> analyst.analyze(job, profile),
                this::lastUsage);
        int overall = analysis.overallScore();

        JobAnalyzedEvent event = JobAnalyzedEvent.of(job, analysis, Instant.now(clock));
        kafkaTemplate.send(Topics.JOBS_ANALYZED, event.jobKey(), event);

        if (overall >= scoreThreshold) {
            log.info("[analysis] jobKey={} scored {} (>= {}) priority={} — forwarded for drafting",
                    job.jobKey(), overall, scoreThreshold, analysis.priority());
        } else {
            log.info("[analysis] jobKey={} scored {} (< {}) — analyzed but below draft threshold",
                    job.jobKey(), overall, scoreThreshold);
        }
        return analysis;
    }

    /** Token usage of the last analyze call, if the analyst adapter tracks it (real providers do). */
    private Optional<LlmUsage> lastUsage() {
        return analyst instanceof UsageAware aware ? aware.lastUsage() : Optional.empty();
    }
}
