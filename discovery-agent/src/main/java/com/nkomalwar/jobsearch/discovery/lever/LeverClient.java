package com.nkomalwar.jobsearch.discovery.lever;

import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Thin HTTP client over the Lever public postings API.
 *
 * <p>Fetches all postings for a single company slug. Unlike Greenhouse, Lever returns a bare JSON
 * array, so we decode into a {@code List<LeverPosting>}. Network/HTTP failures for one board are
 * logged and swallowed as an empty list so a single bad slug never aborts a polling run.</p>
 */
@Component
public class LeverClient {

    private static final Logger log = LoggerFactory.getLogger(LeverClient.class);
    private static final ParameterizedTypeReference<List<LeverDtos.LeverPosting>> POSTING_LIST =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;
    private final String baseUrl;

    public LeverClient(RestClient boardRestClient, DiscoveryProperties properties) {
        this.restClient = boardRestClient;
        this.baseUrl = properties.lever().baseUrl();
    }

    /**
     * @param companySlug the Lever slug, e.g. {@code "netflix"}
     * @return the company's postings, or empty on any fetch failure
     */
    public List<LeverDtos.LeverPosting> fetchPostings(String companySlug) {
        String url = baseUrl + "/" + companySlug + "?mode=json";
        try {
            List<LeverDtos.LeverPosting> postings = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(POSTING_LIST);

            if (postings == null) {
                log.warn("[discovery] empty response for Lever board '{}'", companySlug);
                return List.of();
            }
            log.info("[discovery] fetched {} postings from Lever board '{}'", postings.size(), companySlug);
            return postings;
        } catch (RestClientException e) {
            log.warn("[discovery] failed to fetch Lever board '{}': {}", companySlug, e.getMessage());
            return List.of();
        }
    }
}
