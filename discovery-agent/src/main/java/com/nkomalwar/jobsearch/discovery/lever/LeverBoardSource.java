package com.nkomalwar.jobsearch.discovery.lever;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import com.nkomalwar.jobsearch.discovery.source.BoardSource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link BoardSource} for Lever public postings — fetch each configured slug via
 * {@link LeverClient} and normalize with {@link LeverNormalizer}. The trivial "second source"
 * the plan calls for: proves the discovery agent is genuinely multi-source, not Greenhouse-shaped.
 * With no {@code discovery.lever.companies} configured, {@link #discover()} is a no-op.
 */
@Component
public class LeverBoardSource implements BoardSource {

    private final DiscoveryProperties properties;
    private final LeverClient client;
    private final LeverNormalizer normalizer;

    public LeverBoardSource(DiscoveryProperties properties,
                            LeverClient client,
                            LeverNormalizer normalizer) {
        this.properties = properties;
        this.client = client;
        this.normalizer = normalizer;
    }

    @Override
    public String name() {
        return "lever";
    }

    @Override
    public List<Job> discover() {
        List<Job> jobs = new ArrayList<>();
        for (String company : properties.lever().companies()) {
            for (LeverDtos.LeverPosting dto : client.fetchPostings(company)) {
                Job job = normalizer.normalize(company, dto);
                if (job != null) {
                    jobs.add(job);
                }
            }
        }
        return jobs;
    }
}
