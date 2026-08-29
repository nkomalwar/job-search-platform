package com.nkomalwar.jobsearch.recruiter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Recruiter Intel Agent — consumes {@code jobs.analyzed} for opportunities above the score
 * threshold, suggests recruiter / hiring-manager leads via a {@code RecruiterEnricher} (Spring
 * AI adapter), and publishes {@code contacts.enriched}.
 *
 * <p>Human-in-the-loop and ToS-friendly (decision D3): the agent suggests <em>who to reach out
 * to</em> from the company + role context; it does not scrape people databases and never
 * contacts anyone. The human verifies the leads and does the outreach.</p>
 */
@SpringBootApplication
public class RecruiterAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecruiterAgentApplication.class, args);
    }
}
