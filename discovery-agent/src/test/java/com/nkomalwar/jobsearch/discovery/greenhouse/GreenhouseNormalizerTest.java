package com.nkomalwar.jobsearch.discovery.greenhouse;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for the Greenhouse → canonical {@link Job} mapping. */
class GreenhouseNormalizerTest {

    private final GreenhouseNormalizer normalizer = new GreenhouseNormalizer();

    @Test
    void mapsAllFieldsAndDerivesJobKey() {
        var dto = new GreenhouseDtos.GreenhouseJob(
                101L,
                "Principal Backend Engineer",
                "2026-07-01T10:00:00-04:00",
                "https://boards.greenhouse.io/acme/jobs/101",
                new GreenhouseDtos.Location("Dubai, UAE"),
                "<p>desc</p>");

        Job job = normalizer.normalize("acme", dto);

        assertThat(job).isNotNull();
        assertThat(job.source()).isEqualTo(JobSource.GREENHOUSE);
        assertThat(job.externalId()).isEqualTo("101");
        assertThat(job.company()).isEqualTo("acme");
        assertThat(job.title()).isEqualTo("Principal Backend Engineer");
        assertThat(job.location()).isEqualTo("Dubai, UAE");
        assertThat(job.jobKey()).isEqualTo("greenhouse:101");
        assertThat(job.updatedAt()).isEqualTo(Instant.parse("2026-07-01T14:00:00Z"));
    }

    @Test
    void returnsNullForBlankTitle() {
        var dto = new GreenhouseDtos.GreenhouseJob(
                103L, "", "2026-07-03T09:30:00-04:00", "url", new GreenhouseDtos.Location("Remote"), "c");

        assertThat(normalizer.normalize("acme", dto)).isNull();
    }

    @Test
    void toleratesMissingLocationAndTimestamp() {
        var dto = new GreenhouseDtos.GreenhouseJob(104L, "Staff Engineer", null, "url", null, null);

        Job job = normalizer.normalize("acme", dto);

        assertThat(job).isNotNull();
        assertThat(job.location()).isNull();
        assertThat(job.updatedAt()).isNull();
    }
}
