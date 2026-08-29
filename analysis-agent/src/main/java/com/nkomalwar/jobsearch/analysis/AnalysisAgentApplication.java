package com.nkomalwar.jobsearch.analysis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Job Analysis Agent — consumes {@code jobs.discovered}, scores each opportunity against
 * the candidate profile via an {@code LlmAnalyst} (Spring AI adapter, added in M2), and
 * publishes {@code jobs.analyzed}.
 */
@SpringBootApplication
public class AnalysisAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalysisAgentApplication.class, args);
    }
}
