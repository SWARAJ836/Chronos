package com.chronos.api.repository;

import com.chronos.api.model.Execution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ExecutionRepository extends JpaRepository<Execution, UUID> {

    List<Execution> findByJob_IdOrderByStartedAtDesc(UUID jobId);
}
