package com.nkomalwar.jobsearch.common.domain;

import java.time.Instant;

/**
 * The canonical, source-agnostic representation of a job posting.
 *
 * <p>Every discovery adapter (Greenhouse, Lever, …) normalizes its provider-specific
 * payload into this shape before anything downstream sees it. Downstream agents
 * (analysis, resume) and the tracker only ever deal with {@code Job}, never with a
 * provider's raw JSON.</p>
 *
 * <p>The pair ({@link #source()}, {@link #externalId()}) is the natural key used for
 * dedup — see {@link #jobKey()} for the derived correlation id carried on events.</p>
 *
 * @param source        upstream board the posting came from
 * @param externalId    the board's own id for this posting (stable across polls)
 * @param company       hiring company (board slug or display name)
 * @param title         role title, e.g. "Principal Backend Engineer"
 * @param location      free-text location as advertised, e.g. "Dubai, UAE" / "Remote"
 * @param absoluteUrl   canonical apply/view URL on the source board
 * @param description   full job description (may be HTML from the source)
 * @param updatedAt     last-updated timestamp reported by the source, if any
 */
public record Job(
        JobSource source,
        String externalId,
        String company,
        String title,
        String location,
        String absoluteUrl,
        String description,
        Instant updatedAt
) {

    /**
     * Stable correlation id for this opportunity, used as the {@code jobKey} on every
     * event and as the tracing correlation across services. Derived purely from the
     * natural key so the same posting always maps to the same key.
     */
    public String jobKey() {
        return source.name().toLowerCase() + ":" + externalId;
    }
}
