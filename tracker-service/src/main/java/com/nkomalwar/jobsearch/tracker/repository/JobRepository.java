package com.nkomalwar.jobsearch.tracker.repository;

import com.nkomalwar.jobsearch.tracker.domain.JobEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface JobRepository extends JpaRepository<JobEntity, Long> {

    Optional<JobEntity> findByJobKey(String jobKey);

    /** Backs the paginated jobs query for the M5 UI, ordered by fit score (best first). */
    @Query("""
            select j from JobEntity j
            left join j.analysis a
            order by coalesce(a.overallScore, 0) desc, j.discoveredAt desc
            """)
    Page<JobEntity> findAllRankedByScore(Pageable pageable);
}
