package com.nkomalwar.jobsearch.resume;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Resume Agent — consumes {@code jobs.analyzed} for opportunities above the score
 * threshold, drafts a tailored resume + cover letter via a {@code ResumeWriter} (Spring AI
 * adapter, added in M3) in {@code DRAFT} status, and publishes {@code resume.drafted}.
 *
 * <p>Human-in-the-loop: nothing is ever sent automatically — drafts await review.</p>
 */
@SpringBootApplication
public class ResumeAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResumeAgentApplication.class, args);
    }
}
