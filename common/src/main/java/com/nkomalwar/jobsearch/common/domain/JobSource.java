package com.nkomalwar.jobsearch.common.domain;

/**
 * The upstream board a job was discovered from.
 *
 * <p>Part of a job's natural key ({@code source} + {@code externalId}) so the same posting
 * discovered on repeated polls dedupes to one row. The walking skeleton ships
 * {@link #GREENHOUSE}; {@link #LEVER} is a trivial second adapter and the rest are
 * placeholders for later milestones.</p>
 */
public enum JobSource {
    GREENHOUSE,
    LEVER,
    ASHBY,
    WORKDAY,
    CUSTOM
}
