package com.nkomalwar.jobsearch.discovery.lever;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for the Lever → canonical {@link Job} mapping. */
class LeverNormalizerTest {

    private final LeverNormalizer normalizer = new LeverNormalizer();

    @Test
    void mapsAllFieldsAndDerivesJobKey() {
        var dto = new LeverDtos.LeverPosting(
                "abc-123",
                "Principal Platform Engineer",
                "https://jobs.lever.co/netflix/abc-123",
                "Plain text description",
                "<p>HTML description</p>",
                1_719_835_200_000L,   // 2024-07-01T12:00:00Z in epoch millis
                new LeverDtos.Categories("Remote - Europe"));

        Job job = normalizer.normalize("netflix", dto);

        assertThat(job).isNotNull();
        assertThat(job.source()).isEqualTo(JobSource.LEVER);
        assertThat(job.externalId()).isEqualTo("abc-123");
        assertThat(job.company()).isEqualTo("netflix");
        assertThat(job.title()).isEqualTo("Principal Platform Engineer");
        assertThat(job.location()).isEqualTo("Remote - Europe");
        assertThat(job.absoluteUrl()).isEqualTo("https://jobs.lever.co/netflix/abc-123");
        assertThat(job.jobKey()).isEqualTo("lever:abc-123");
        // Prefers the plain-text description over the HTML one.
        assertThat(job.description()).isEqualTo("Plain text description");
        assertThat(job.updatedAt()).isEqualTo(Instant.ofEpochMilli(1_719_835_200_000L));
    }

    @Test
    void fallsBackToHtmlDescriptionWhenPlainAbsent() {
        var dto = new LeverDtos.LeverPosting(
                "def-456", "Staff Engineer", "url", null, "<p>HTML only</p>", null,
                new LeverDtos.Categories("Remote"));

        Job job = normalizer.normalize("netflix", dto);

        assertThat(job).isNotNull();
        assertThat(job.description()).isEqualTo("<p>HTML only</p>");
        // Missing createdAt tolerated.
        assertThat(job.updatedAt()).isNull();
    }

    @Test
    void returnsNullForBlankTitle() {
        var dto = new LeverDtos.LeverPosting(
                "ghi-789", "", "url", "desc", "desc", 1L, new LeverDtos.Categories("Remote"));

        assertThat(normalizer.normalize("netflix", dto)).isNull();
    }

    @Test
    void returnsNullForMissingId() {
        var dto = new LeverDtos.LeverPosting(
                null, "Staff Engineer", "url", "desc", "desc", 1L, new LeverDtos.Categories("Remote"));

        assertThat(normalizer.normalize("netflix", dto)).isNull();
    }

    @Test
    void toleratesMissingCategories() {
        var dto = new LeverDtos.LeverPosting(
                "jkl-012", "Engineer", "url", "desc", "desc", 1L, null);

        Job job = normalizer.normalize("netflix", dto);

        assertThat(job).isNotNull();
        assertThat(job.location()).isNull();
    }
}
