package com.nkomalwar.jobsearch.discovery.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Redis-backed dedup — active under the {@code redis} profile. Survives restarts and is shared
 * across discovery instances, so horizontally-scaled polling doesn't re-publish the same posting.
 *
 * <p>Each job's change-signature is stored at {@code discovery:seen:<jobKey>}. The seen-check is a
 * single atomic {@code GETSET}: it writes the new signature and returns the old one, exactly
 * mirroring {@link InMemorySeenJobRegistry}'s {@code Map.put} — no read-then-write race between
 * concurrent pollers. Keys carry a TTL so slugs that stop being polled don't accumulate forever;
 * re-publishing a long-dormant posting after expiry is harmless (idempotent downstream).</p>
 */
@Component
@Profile("redis")
public class RedisSeenJobRegistry implements SeenJobRegistry {

    static final String KEY_PREFIX = "discovery:seen:";

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public RedisSeenJobRegistry(StringRedisTemplate redis,
                                @org.springframework.beans.factory.annotation.Value(
                                        "${discovery.dedup.ttl:P30D}") Duration ttl) {
        this.redis = redis;
        this.ttl = ttl;
    }

    @Override
    public boolean isNewOrChanged(Job job) {
        String key = KEY_PREFIX + job.jobKey();
        String signature = SeenJobRegistry.signatureOf(job);
        // GETSET: atomically store the new signature and hand back the previous one.
        String previous = redis.opsForValue().getAndSet(key, signature);
        // Refresh the TTL on every sighting so actively-polled postings stay put.
        redis.expire(key, ttl);
        return previous == null || !previous.equals(signature);
    }
}
