package com.nkomalwar.jobsearch.recruiter.kafka;

import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.recruiter.service.RecruiterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code jobs.analyzed} and asks the {@link RecruiterService} to suggest leads (if the
 * job clears the threshold). Runs in parallel with the resume agent off the same topic — both
 * fan out from {@code jobs.analyzed} on their own consumer groups.
 */
@Component
public class JobAnalyzedListener {

    private static final Logger log = LoggerFactory.getLogger(JobAnalyzedListener.class);

    private final RecruiterService recruiterService;

    public JobAnalyzedListener(RecruiterService recruiterService) {
        this.recruiterService = recruiterService;
    }

    @KafkaListener(topics = Topics.JOBS_ANALYZED, groupId = "recruiter-agent")
    public void onJobAnalyzed(JobAnalyzedEvent event) {
        log.info("[recruiter] received jobs.analyzed jobKey={}", event.jobKey());
        try {
            recruiterService.enrichIfEligible(event.job(), event.analysis());
        } catch (Exception e) {
            log.error("[recruiter] failed to enrich jobKey={}: {}", event.jobKey(), e.getMessage(), e);
        }
    }
}
