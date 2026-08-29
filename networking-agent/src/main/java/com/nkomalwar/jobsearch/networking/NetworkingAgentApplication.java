package com.nkomalwar.jobsearch.networking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Networking Agent — consumes {@code contacts.enriched}, drafts a personalized outreach message
 * for each suggested lead via a {@code NetworkingWriter} (Spring AI adapter), and publishes
 * {@code outreach.drafted}.
 *
 * <p>Human-in-the-loop and ToS-friendly (decision D3): the agent only <em>drafts</em> messages
 * from the role + lead + candidate-profile context. Nothing is sent, and there is no LinkedIn /
 * email automation — the human reviews, personalizes, and sends each message themselves.</p>
 */
@SpringBootApplication
public class NetworkingAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(NetworkingAgentApplication.class, args);
    }
}
