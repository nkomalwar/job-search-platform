package com.nkomalwar.jobsearch.tracker.web.dto;

import java.util.List;

/**
 * The Market Intel aggregate — the analytics rollup across every posting the Market Intel agent
 * has read, shaped for the M5 "Market" screen. Candidate-agnostic: it describes the labour market,
 * not any one opportunity.
 *
 * @param totalPostings          how many postings have a market signal (the sample size)
 * @param topTechnologies        most-demanded technologies, most-frequent first
 * @param seniorityDistribution  count of postings per seniority band
 * @param remoteDistribution     count of postings per remote policy
 * @param hiringByCompany        posting count per company (hiring velocity), busiest first
 * @param compensation           compensation stats across postings that stated a range
 */
public record MarketIntelView(
        long totalPostings,
        List<TechDemand> topTechnologies,
        List<Count> seniorityDistribution,
        List<Count> remoteDistribution,
        List<Count> hiringByCompany,
        CompensationStats compensation
) {

    /** One technology and how many postings asked for it. */
    public record TechDemand(String technology, long count) {
    }

    /** A generic label→count bucket for a distribution (seniority band, remote policy, company). */
    public record Count(String label, long count) {
    }

    /**
     * Compensation across postings that stated a range (others are ignored).
     *
     * @param postingsWithComp how many postings stated a range (the basis for the averages)
     * @param minAnnual        lowest stated lower-bound seen
     * @param maxAnnual        highest stated upper-bound seen
     * @param avgMinAnnual     average of stated lower bounds
     * @param avgMaxAnnual     average of stated upper bounds
     * @param currency         the currency these figures are reported in (dominant currency seen)
     */
    public record CompensationStats(
            long postingsWithComp,
            Integer minAnnual,
            Integer maxAnnual,
            Integer avgMinAnnual,
            Integer avgMaxAnnual,
            String currency
    ) {
    }
}
