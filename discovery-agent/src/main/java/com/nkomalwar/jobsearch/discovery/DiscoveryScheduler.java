package com.nkomalwar.jobsearch.discovery;

import com.nkomalwar.jobsearch.discovery.service.DiscoveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Triggers a discovery run on the configured cron ({@code discovery.poll-cron}).
 *
 * <p>Thin by design — all logic lives in {@link DiscoveryService} so it can be tested and
 * triggered independently of the schedule.</p>
 */
@Component
public class DiscoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(DiscoveryScheduler.class);

    private final DiscoveryService discoveryService;

    public DiscoveryScheduler(DiscoveryService discoveryService) {
        this.discoveryService = discoveryService;
    }

    @Scheduled(cron = "${discovery.poll-cron}")
    public void poll() {
        log.info("[discovery] scheduled poll starting");
        discoveryService.discoverAll();
    }
}
