package com.nkomalwar.jobsearch.discovery.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.discovery.kafka.JobEventPublisher;
import com.nkomalwar.jobsearch.discovery.source.BoardSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Orchestrates one discovery run: for every configured {@link BoardSource} (Greenhouse, Lever, …),
 * fetch + normalize → dedup → publish. Provider-agnostic — each source hides its own API shape and
 * returns canonical {@link Job}s, so adding a board is a new {@code BoardSource} bean and nothing
 * here changes. Kept free of scheduling and transport concerns so it is trivially unit-testable and
 * can be triggered on demand (e.g. by a future REST endpoint) as well as by the cron.
 */
@Service
public class DiscoveryService {

    private static final Logger log = LoggerFactory.getLogger(DiscoveryService.class);

    private final List<BoardSource> sources;
    private final SeenJobRegistry seenJobs;
    private final JobEventPublisher publisher;
    private final AgentTelemetry telemetry;

    public DiscoveryService(List<BoardSource> sources,
                            SeenJobRegistry seenJobs,
                            JobEventPublisher publisher,
                            AgentTelemetry telemetry) {
        this.sources = sources;
        this.seenJobs = seenJobs;
        this.publisher = publisher;
        this.telemetry = telemetry;
    }

    /**
     * Poll every configured board across every source once.
     *
     * @return the number of jobs published this run (new or changed)
     */
    public int discoverAll() {
        int published = 0;
        for (BoardSource source : sources) {
            published += discoverSource(source);
        }
        log.info("[discovery] run complete, published {} new/changed jobs across {} source(s)",
                published, sources.size());
        return published;
    }

    private int discoverSource(BoardSource source) {
        int published = 0;
        for (Job job : source.discover()) {
            if (seenJobs.isNewOrChanged(job)) {
                // Telemetry: one agent run per published job, so the tracker's activity view
                // and Prometheus see discovery's throughput and latency per opportunity.
                telemetry.record(job.jobKey(), "discovery", "publish", () -> {
                    publisher.publishDiscovered(job);
                    return null;
                });
                published++;
            }
        }
        log.debug("[discovery] source '{}' published {} new/changed jobs", source.name(), published);
        return published;
    }
}
