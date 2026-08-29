package com.nkomalwar.jobsearch.discovery.greenhouse;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import com.nkomalwar.jobsearch.discovery.source.BoardSource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link BoardSource} for Greenhouse public boards — fetch each configured slug via
 * {@link GreenhouseClient} and normalize with {@link GreenhouseNormalizer}. All the Greenhouse
 * shape stays behind this adapter; {@code DiscoveryService} only sees canonical {@link Job}s.
 */
@Component
public class GreenhouseBoardSource implements BoardSource {

    private final DiscoveryProperties properties;
    private final GreenhouseClient client;
    private final GreenhouseNormalizer normalizer;

    public GreenhouseBoardSource(DiscoveryProperties properties,
                                 GreenhouseClient client,
                                 GreenhouseNormalizer normalizer) {
        this.properties = properties;
        this.client = client;
        this.normalizer = normalizer;
    }

    @Override
    public String name() {
        return "greenhouse";
    }

    @Override
    public List<Job> discover() {
        List<Job> jobs = new ArrayList<>();
        for (String company : properties.greenhouse().companies()) {
            for (GreenhouseDtos.GreenhouseJob dto : client.fetchJobs(company)) {
                Job job = normalizer.normalize(company, dto);
                if (job != null) {
                    jobs.add(job);
                }
            }
        }
        return jobs;
    }
}
