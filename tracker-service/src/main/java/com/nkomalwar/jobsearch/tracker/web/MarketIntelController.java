package com.nkomalwar.jobsearch.tracker.web;

import com.nkomalwar.jobsearch.tracker.service.MarketIntelService;
import com.nkomalwar.jobsearch.tracker.web.dto.MarketIntelView;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL read resolver for the market-intelligence rollup — the analytics read model that feeds
 * the M5 "Market" screen (top technologies, hiring velocity, seniority/remote mix, comp ranges).
 * Read-only; signals are written by the {@code market.signal} listener.
 */
@Controller
public class MarketIntelController {

    private final MarketIntelService marketIntel;

    public MarketIntelController(MarketIntelService marketIntel) {
        this.marketIntel = marketIntel;
    }

    @QueryMapping
    public MarketIntelView marketIntel() {
        return marketIntel.aggregate();
    }
}
