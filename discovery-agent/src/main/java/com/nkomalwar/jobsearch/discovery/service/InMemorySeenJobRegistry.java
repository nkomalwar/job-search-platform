package com.nkomalwar.jobsearch.discovery.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory dedup — the default when Redis isn't enabled. Fine for a single dev instance; state
 * resets on restart (safe: at worst a batch is re-published and idempotently upserted downstream)
 * and isn't shared across instances. For durable, multi-instance dedup, run the {@code redis}
 * profile and {@link RedisSeenJobRegistry} takes over.
 */
@Component
@Profile("!redis")
public class InMemorySeenJobRegistry implements SeenJobRegistry {

    private final Map<String, String> seen = new ConcurrentHashMap<>();

    @Override
    public boolean isNewOrChanged(Job job) {
        String signature = SeenJobRegistry.signatureOf(job);
        String previous = seen.put(job.jobKey(), signature);
        return previous == null || !previous.equals(signature);
    }
}
