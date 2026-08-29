package com.nkomalwar.jobsearch.tracker.repository;

import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ArtifactRepository extends JpaRepository<ArtifactEntity, Long> {

    List<ArtifactEntity> findByStatus(ArtifactEntity.Status status);

    List<ArtifactEntity> findByJobId(Long jobId);
}
