package com.nkomalwar.jobsearch.discovery.greenhouse;

import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Thin HTTP client over the Greenhouse public board API.
 *
 * <p>Fetches the full job list (with content) for a single board slug. Network/HTTP
 * failures for one board are logged and swallowed as an empty list so a single bad slug
 * never aborts a whole polling run.</p>
 */
@Component
public class GreenhouseClient {

    private static final Logger log = LoggerFactory.getLogger(GreenhouseClient.class);

    private final RestClient restClient;
    private final String baseUrl;

    public GreenhouseClient(RestClient boardRestClient, DiscoveryProperties properties) {
        this.restClient = boardRestClient;
        this.baseUrl = properties.greenhouse().baseUrl();
    }

    /**
     * @param companySlug the board slug, e.g. {@code "stripe"}
     * @return the board's postings (with descriptions), or empty on any fetch failure
     */
    public List<GreenhouseDtos.GreenhouseJob> fetchJobs(String companySlug) {
        String url = baseUrl + "/" + companySlug + "/jobs?content=true";
        try {
            GreenhouseDtos.JobsResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(GreenhouseDtos.JobsResponse.class);

            if (response == null || response.jobs() == null) {
                log.warn("[discovery] empty response for board '{}'", companySlug);
                return List.of();
            }
            log.info("[discovery] fetched {} jobs from board '{}'", response.jobs().size(), companySlug);
            return response.jobs();
        } catch (RestClientException e) {
            log.warn("[discovery] failed to fetch board '{}': {}", companySlug, e.getMessage());
            return List.of();
        }
    }
}
