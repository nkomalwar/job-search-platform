package com.nkomalwar.jobsearch.common.domain;

import java.util.List;

/**
 * The Market Intel agent's structured read of a single job posting's <em>market</em> signals —
 * the labour-market facts buried in the free-text JD that the canonical {@link Job} doesn't carry.
 *
 * <p>Unlike {@link AnalysisResult}, this is <b>candidate-agnostic</b>: it describes the market
 * (what companies are hiring for, at what level, for what pay, remote or not), not the fit of any
 * one person. Aggregated across many postings it powers salary trends, in-demand technologies, and
 * hiring-velocity analytics — so this is exactly the shape the LLM is asked to extract (Spring AI
 * structured output); keep it flat and self-describing so field names double as prompt hints.</p>
 *
 * @param technologies       concrete technologies / tools / languages the JD asks for
 *                           (normalized short names, e.g. "Kafka", "Kubernetes", "Java")
 * @param seniority          seniority band the role sits at (see {@link Seniority})
 * @param remotePolicy       the role's location/remote arrangement (see {@link RemotePolicy})
 * @param compensationMin    lower bound of stated annual compensation, or null if none given
 * @param compensationMax    upper bound of stated annual compensation, or null if none given
 * @param compensationCurrency ISO-ish currency code for the comp figures ("USD", "EUR", …), or null
 * @param summary            one short sentence framing what the market signal says about this role
 */
public record MarketSignal(
        List<String> technologies,
        Seniority seniority,
        RemotePolicy remotePolicy,
        Integer compensationMin,
        Integer compensationMax,
        String compensationCurrency,
        String summary
) {

    /** Coarse seniority band inferred from the JD's title + requirements. */
    public enum Seniority {
        JUNIOR,
        MID,
        SENIOR,
        STAFF,
        PRINCIPAL,
        MANAGER,
        DIRECTOR,
        UNKNOWN
    }

    /** How the role treats location — the single most-asked market question. */
    public enum RemotePolicy {
        REMOTE,
        HYBRID,
        ONSITE,
        UNKNOWN
    }
}
