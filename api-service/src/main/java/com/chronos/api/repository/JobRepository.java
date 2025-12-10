package com.chronos.api.repository;

import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface JobRepository extends JpaRepository<Job, UUID>, JpaSpecificationExecutor<Job> {
    //  for filtering by owner later
    List<Job> findByOwnerId(UUID ownerId);

    // (Required by JobSchedulerService)
    List<Job> findByStatus(JobStatus status);

    long countByStatus(JobStatus status);

}
