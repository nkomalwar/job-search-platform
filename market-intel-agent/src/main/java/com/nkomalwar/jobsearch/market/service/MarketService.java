package com.nkomalwar.jobsearch.market.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.event.MarketSignalEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.MarketAnalyst;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Reads the market signal out of a discovered posting and publishes {@code market.signal}.
 *
 * <p>No score gate and no candidate context — every posting is a market data point, so the agent
 * analyzes them all. Depends only on the {@link MarketAnalyst} port; the concrete provider is a
 * configuration concern. The extracted signal feeds the tracker's analytics read model, aggregated
 * across postings into trends (it is not per-candidate advice).</p>
 */
@Service
public class MarketService {

    private static final Logger log = LoggerFactory.getLogger(MarketService.class);

    private final MarketAnalyst analyst;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AgentTelemetry telemetry;
    private final Clock clock;
    private final String model;

    public MarketService(MarketAnalyst analyst,
                         KafkaTemplate<String, Object> kafkaTemplate,
                         AgentTelemetry telemetry,
                         Clock clock,
                         @Value("${spring.ai.ollama.chat.options.model:fake}") String model) {
        this.analyst = analyst;
        this.kafkaTemplate = kafkaTemplate;
        this.telemetry = telemetry;
        this.clock = clock;
        this.model = model;
    }

    /**
     * Extract and publish the market signal for a posting.
     *
     * @return the published event (always present — every posting yields a signal)
     */
    public Optional<MarketSignalEvent> analyze(Job job) {
        // Instrument the extraction call: timing + Prometheus + token usage (real adapters only).
        MarketSignal signal = telemetry.recordLlm(
                job.jobKey(), "market-intel", "analyze", model,
                () -> analyst.analyze(job),
                this::lastUsage);
        MarketSignalEvent event = MarketSignalEvent.of(job, signal, Instant.now(clock));
        kafkaTemplate.send(Topics.MARKET_SIGNAL, event.jobKey(), event);
        log.info("[market] published market.signal jobKey={} ({} techs, seniority={}, remote={})",
                job.jobKey(),
                signal.technologies() == null ? 0 : signal.technologies().size(),
                signal.seniority(), signal.remotePolicy());
        return Optional.of(event);
    }

    /** Token usage of the last analyze call, if the adapter tracks it (real providers do). */
    private Optional<LlmUsage> lastUsage() {
        return analyst instanceof UsageAware aware ? aware.lastUsage() : Optional.empty();
    }
}
