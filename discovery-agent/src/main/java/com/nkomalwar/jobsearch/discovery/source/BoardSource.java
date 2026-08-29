package com.nkomalwar.jobsearch.discovery.source;

import com.nkomalwar.jobsearch.common.domain.Job;

import java.util.List;

/**
 * A public job board the discovery agent polls. Each adapter (Greenhouse, Lever, …) fetches its
 * configured company boards and normalizes every posting into the canonical {@link Job} — so
 * {@code DiscoveryService} stays provider-agnostic and just dedups + publishes what the sources
 * return. Adding a board (Ashby, Workday, …) is a new {@code BoardSource} bean, nothing else.
 */
public interface BoardSource {

    /** Human-readable name for logging, e.g. {@code "greenhouse"}. */
    String name();

    /** Fetch and normalize every posting across this source's configured boards. */
    List<Job> discover();
}
