package com.nkomalwar.jobsearch.tracker.repository;

import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<ApplicationEntity, Long> {

    List<ApplicationEntity> findByStage(ApplicationEntity.Stage stage);
}
