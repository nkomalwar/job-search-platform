package com.nkomalwar.jobsearch.tracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Tracker Service — the CRM of record and API surface.
 *
 * <p>Consumes every event on the choreography ({@code jobs.discovered}, {@code jobs.analyzed},
 * {@code resume.drafted}), persists the opportunity graph to Postgres, and exposes a
 * REST + GraphQL API designed to back the M5 React SPA (paginated job/analysis/artifact/
 * application queries, draft approve/edit/reject and stage-transition mutations). Also
 * generates the interim Markdown daily digest.</p>
 */
@SpringBootApplication
public class TrackerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrackerServiceApplication.class, args);
    }
}
