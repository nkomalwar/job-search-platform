package com.nkomalwar.jobsearch.analysis.kafka;

import com.nkomalwar.jobsearch.analysis.service.AnalysisService;
import com.nkomalwar.jobsearch.common.event.JobDiscoveredEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code jobs.discovered} and hands each job to the {@link AnalysisService}.
 *
 * <p>Failures are logged and swallowed so one bad job (e.g. a transient LLM error) doesn't
 * stall the partition. A later milestone can add a retry/DLQ policy — noted, not silently
 * dropped.</p>
 */
@Component
public class JobDiscoveredListener {

    private static final Logger log = LoggerFactory.getLogger(JobDiscoveredListener.class);

    private final AnalysisService analysisService;

    public JobDiscoveredListener(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @KafkaListener(topics = Topics.JOBS_DISCOVERED, groupId = "analysis-agent")
    public void onJobDiscovered(JobDiscoveredEvent event) {
        log.info("[analysis] received jobs.discovered jobKey={}", event.jobKey());
        try {
            analysisService.analyzeAndPublish(event.job());
        } catch (Exception e) {
            log.error("[analysis] failed to analyze jobKey={}: {}", event.jobKey(), e.getMessage(), e);
        }
    }
}
