package com.nkomalwar.jobsearch.discovery.lever;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * DTOs mirroring the Lever public postings API response shape.
 *
 * <p>Endpoint: {@code GET https://api.lever.co/v0/postings/{slug}?mode=json} — no auth, JSON,
 * public. The response is a top-level JSON array of postings. Only the fields we normalize are
 * mapped; everything else is ignored so the contract survives Lever adding fields.</p>
 */
public final class LeverDtos {

    private LeverDtos() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LeverPosting(
            String id,
            // Lever's role title lives in "text".
            String text,
            String hostedUrl,
            // Plain-text description (Lever also returns HTML "description"); prefer plain.
            String descriptionPlain,
            String description,
            // Epoch millis the posting was created/last updated.
            Long createdAt,
            Categories categories
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Categories(String location) {
    }
}
