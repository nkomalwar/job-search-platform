package com.nkomalwar.jobsearch.common.domain;

/**
 * A recruiter or hiring-manager lead the Recruiter Intel agent surfaces for an opportunity.
 *
 * <p>Deliberately ToS-friendly and human-in-the-loop (decision D3): the agent does <em>not</em>
 * scrape LinkedIn or a people-search API. It reasons from the company + role to suggest
 * <em>who to reach out to</em> — usually a role-based target ("Engineering Hiring Manager at
 * Stripe") with a suggested search angle, and only a specific named person when the job/company
 * context genuinely supports it. The human verifies and does the actual outreach.</p>
 *
 * <p>{@link #confidence} (0–100) is the agent's own estimate of how solid the lead is, so the
 * UI can sort the strong ones first. {@link #source} is a short provenance note (how the lead
 * was derived) shown to the human.</p>
 *
 * @param name        the person or role-based target (e.g. "VP of Engineering", "Jane Doe")
 * @param title       their title / function, if distinct from {@code name}
 * @param linkedinUrl a LinkedIn search or profile URL to start from, or {@code null}
 * @param email       an email if one is confidently known, else {@code null} (never guessed)
 * @param confidence  the agent's confidence this is a useful, real lead (0–100)
 * @param source      short note on how the lead was derived (shown to the human)
 */
public record Contact(
        String name,
        String title,
        String linkedinUrl,
        String email,
        int confidence,
        String source
) {
}
