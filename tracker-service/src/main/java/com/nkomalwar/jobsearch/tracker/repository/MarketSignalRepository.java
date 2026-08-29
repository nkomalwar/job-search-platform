package com.nkomalwar.jobsearch.tracker.repository;

import com.nkomalwar.jobsearch.tracker.domain.MarketSignalEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Read/write access to the standalone market-signal analytics read model. The aggregate rollups
 * (top technologies, hiring velocity, seniority/remote distributions, comp stats) are computed in
 * {@code MarketIntelService} over these rows — at portfolio scale (hundreds of postings) an
 * in-memory tally is simpler and clearer than SQL group-bys, especially for the JSON tech array.
 */
public interface MarketSignalRepository extends JpaRepository<MarketSignalEntity, Long> {

    Optional<MarketSignalEntity> findByJobKey(String jobKey);

    /** All signals, newest first — the feed and the source for the aggregate rollup. */
    List<MarketSignalEntity> findAllByOrderByOccurredAtDesc();
}
