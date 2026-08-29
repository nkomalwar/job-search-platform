package com.nkomalwar.jobsearch.market;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Market Intel Agent — consumes {@code jobs.discovered}, reads the market signals out of each
 * posting (demanded technologies, seniority band, compensation hints, remote policy) via a
 * {@code MarketAnalyst} (Spring AI adapter), and publishes {@code market.signal}.
 *
 * <p>Unlike the fit-scoring and drafting agents, Market Intel is <em>candidate-agnostic</em>: it
 * describes the labour market, not the fit of any one person. The tracker aggregates its signals
 * across many postings into salary trends, in-demand technologies, and hiring-velocity analytics —
 * a read model of its own, distinct from the per-opportunity graph.</p>
 */
@SpringBootApplication
public class MarketIntelAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketIntelAgentApplication.class, args);
    }
}
