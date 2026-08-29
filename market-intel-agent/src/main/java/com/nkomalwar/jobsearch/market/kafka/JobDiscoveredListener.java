package com.nkomalwar.jobsearch.market.kafka;

import com.nkomalwar.jobsearch.common.event.JobDiscoveredEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.market.service.MarketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code jobs.discovered} and asks the {@link MarketService} to read the posting's market
 * signal. Runs off the raw discovery stream — every posting is a market data point, regardless of
 * candidate fit — on its own consumer group, in parallel with the analysis agent.
 */
@Component
public class JobDiscoveredListener {

    private static final Logger log = LoggerFactory.getLogger(JobDiscoveredListener.class);

    private final MarketService marketService;

    public JobDiscoveredListener(MarketService marketService) {
        this.marketService = marketService;
    }

    @KafkaListener(topics = Topics.JOBS_DISCOVERED, groupId = "market-intel-agent")
    public void onJobDiscovered(JobDiscoveredEvent event) {
        log.info("[market] received jobs.discovered jobKey={}", event.jobKey());
        try {
            marketService.analyze(event.job());
        } catch (Exception e) {
            log.error("[market] failed to analyze jobKey={}: {}", event.jobKey(), e.getMessage(), e);
        }
    }
}
