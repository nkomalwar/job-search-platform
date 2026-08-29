package com.nkomalwar.jobsearch.discovery.lever;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Maps a provider-specific {@link LeverDtos.LeverPosting} into the canonical {@link Job}. The
 * boundary that keeps Lever's shape out of the rest of the system — everything downstream sees
 * only {@code Job}.
 */
@Component
public class LeverNormalizer {

    private static final Logger log = LoggerFactory.getLogger(LeverNormalizer.class);

    /**
     * @param companySlug the Lever slug, used as the company name until enrichment adds a
     *                    display name
     * @param dto         the raw Lever posting
     * @return the canonical job, or {@code null} if the posting lacks the fields required to
     *         form a natural key (id / title)
     */
    public Job normalize(String companySlug, LeverDtos.LeverPosting dto) {
        if (dto.id() == null || dto.id().isBlank() || dto.text() == null || dto.text().isBlank()) {
            log.warn("[discovery] skipping malformed Lever posting from '{}': id={}, text={}",
                    companySlug, dto.id(), dto.text());
            return null;
        }

        String location = dto.categories() != null ? dto.categories().location() : null;
        String description = dto.descriptionPlain() != null ? dto.descriptionPlain() : dto.description();
        return new Job(
                JobSource.LEVER,
                dto.id(),
                companySlug,
                dto.text(),
                location,
                dto.hostedUrl(),
                description,
                // Lever reports createdAt as epoch millis.
                dto.createdAt() != null ? Instant.ofEpochMilli(dto.createdAt()) : null);
    }
}
