package com.nkomalwar.jobsearch.resume.kafka;

import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.resume.service.ResumeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code jobs.analyzed} and asks the {@link ResumeService} to draft (if the job
 * clears the threshold).
 */
@Component
public class JobAnalyzedListener {

    private static final Logger log = LoggerFactory.getLogger(JobAnalyzedListener.class);

    private final ResumeService resumeService;

    public JobAnalyzedListener(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @KafkaListener(topics = Topics.JOBS_ANALYZED, groupId = "resume-agent")
    public void onJobAnalyzed(JobAnalyzedEvent event) {
        log.info("[resume] received jobs.analyzed jobKey={}", event.jobKey());
        try {
            resumeService.draftIfEligible(event.job(), event.analysis());
        } catch (Exception e) {
            log.error("[resume] failed to draft jobKey={}: {}", event.jobKey(), e.getMessage(), e);
        }
    }
}
