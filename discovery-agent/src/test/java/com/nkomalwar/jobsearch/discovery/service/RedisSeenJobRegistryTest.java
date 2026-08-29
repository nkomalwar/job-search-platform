package com.nkomalwar.jobsearch.discovery.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the Redis dedup adapter against a real Redis (Testcontainers): under the {@code redis}
 * profile the wired {@link SeenJobRegistry} is the Redis-backed one, and it enforces the same
 * new / unchanged / changed semantics as the in-memory adapter — but against durable, shared
 * state. This is the multi-instance dedup the plan's §5 hardening list calls for.
 */
@SpringBootTest
@ActiveProfiles("redis")
@Testcontainers
class RedisSeenJobRegistryTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    SeenJobRegistry registry;

    @Autowired
    StringRedisTemplate redisTemplate;

    private static Job job(String externalId, Instant updatedAt) {
        return new Job(JobSource.GREENHOUSE, externalId, "Acme", "Staff Engineer",
                "Remote", "https://boards.greenhouse.io/acme/jobs/" + externalId,
                "Build things.", updatedAt);
    }

    @Test
    void wiresTheRedisAdapterUnderTheRedisProfile() {
        assertThat(registry).isInstanceOf(RedisSeenJobRegistry.class);
    }

    @Test
    void publishesNewSuppressesUnchangedRepublishesChanged() {
        Job first = job("100", Instant.parse("2026-07-24T00:00:00Z"));

        // First sighting → new → publish.
        assertThat(registry.isNewOrChanged(first)).isTrue();
        // Identical re-poll → suppressed.
        assertThat(registry.isNewOrChanged(first)).isFalse();

        // Same posting, newer updated_at → changed → re-publish.
        Job updated = job("100", Instant.parse("2026-07-25T09:30:00Z"));
        assertThat(registry.isNewOrChanged(updated)).isTrue();
        // And that new signature is now the suppressing one.
        assertThat(registry.isNewOrChanged(updated)).isFalse();
    }

    @Test
    void survivesAcrossAdapterInstancesSharingRedis() {
        Job job = job("200", Instant.parse("2026-07-24T00:00:00Z"));
        assertThat(registry.isNewOrChanged(job)).isTrue();

        // A fresh adapter over the same Redis (mirrors a second discovery instance / a restart)
        // still sees the posting as already-published — the whole point of durable dedup.
        RedisSeenJobRegistry other = new RedisSeenJobRegistry(redisTemplate, Duration.ofDays(30));
        assertThat(other.isNewOrChanged(job)).isFalse();
    }
}
