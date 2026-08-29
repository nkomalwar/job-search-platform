package com.nkomalwar.jobsearch.common.event;

/**
 * Canonical Kafka topic names for the job-search choreography.
 *
 * <p>Centralized here so producers and consumers cannot drift on topic strings — a
 * lesson carried over from the topic-per-step naming in the event-driven-saga project.</p>
 */
public final class Topics {

    private Topics() {
    }

    /** Discovery Agent → normalized new/updated postings. */
    public static final String JOBS_DISCOVERED = "jobs.discovered";

    /** Job Analysis Agent → scored opportunities. */
    public static final String JOBS_ANALYZED = "jobs.analyzed";

    /** Resume Agent → tailored resume + cover-letter draft references. */
    public static final String RESUME_DRAFTED = "resume.drafted";

    /** Recruiter Intel Agent → suggested recruiter / hiring-manager leads for a role. */
    public static final String CONTACTS_ENRICHED = "contacts.enriched";

    /** Networking Agent → drafted outreach messages for a role's suggested leads. */
    public static final String OUTREACH_DRAFTED = "outreach.drafted";

    /** Market Intel Agent → extracted market signals (demanded tech, seniority, comp) per posting. */
    public static final String MARKET_SIGNAL = "market.signal";

    /**
     * Every agent → per-run telemetry ({@link AgentRunEvent}). Cross-cutting observability,
     * not a business milestone; kept on its own topic so telemetry never back-pressures the
     * domain-flow topics above.
     */
    public static final String AGENT_RUNS = "agent.runs";
}
