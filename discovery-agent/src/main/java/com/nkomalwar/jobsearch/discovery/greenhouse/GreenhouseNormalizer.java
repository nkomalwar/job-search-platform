package com.nkomalwar.jobsearch.discovery.greenhouse;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * Maps a provider-specific {@link GreenhouseDtos.GreenhouseJob} into the canonical
 * {@link Job}. This is the boundary that keeps Greenhouse's shape out of the rest of the
 * system — everything downstream sees only {@code Job}.
 */
@Component
public class GreenhouseNormalizer {

    private static final Logger log = LoggerFactory.getLogger(GreenhouseNormalizer.class);

    /**
     * @param companySlug the board slug, used as the company name until enrichment adds a
     *                    display name
     * @param dto         the raw Greenhouse posting
     * @return the canonical job, or {@code null} if the posting lacks the fields required
     *         to form a natural key (id / title)
     */
    public Job normalize(String companySlug, GreenhouseDtos.GreenhouseJob dto) {
        if (dto.id() == null || dto.title() == null || dto.title().isBlank()) {
            log.warn("[discovery] skipping malformed job from board '{}': id={}, title={}",
                    companySlug, dto.id(), dto.title());
            return null;
        }

        String location = dto.location() != null ? dto.location().name() : null;
        return new Job(
                JobSource.GREENHOUSE,
                String.valueOf(dto.id()),
                companySlug,
                dto.title(),
                location,
                dto.absoluteUrl(),
                dto.content(),
                parseUpdatedAt(dto.updatedAt()));
    }

    private Instant parseUpdatedAt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            // Greenhouse returns ISO-8601 with offset, e.g. "2026-07-01T10:00:00-04:00".
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            try {
                return java.time.OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException ex) {
                log.debug("[discovery] unparseable updated_at '{}'", value);
                return null;
            }
        }
    }
}
