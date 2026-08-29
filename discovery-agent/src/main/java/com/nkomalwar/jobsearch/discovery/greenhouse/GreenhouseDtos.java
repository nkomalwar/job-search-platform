package com.nkomalwar.jobsearch.discovery.greenhouse;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * DTOs mirroring the Greenhouse public board API response shape.
 *
 * <p>Endpoint: {@code GET https://boards-api.greenhouse.io/v1/boards/{slug}/jobs?content=true}
 * — no auth, JSON, public. Only the fields we normalize are mapped; everything else is
 * ignored so the contract is resilient to Greenhouse adding fields.</p>
 */
public final class GreenhouseDtos {

    private GreenhouseDtos() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record JobsResponse(List<GreenhouseJob> jobs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GreenhouseJob(
            Long id,
            String title,
            @JsonProperty("updated_at") String updatedAt,
            @JsonProperty("absolute_url") String absoluteUrl,
            Location location,
            // Present only when the request includes ?content=true. HTML-encoded.
            String content
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Location(String name) {
    }
}
