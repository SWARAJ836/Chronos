package com.chronos.api.controller;

import com.chronos.api.model.JobStatus;
import com.chronos.api.repository.JobRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/metrics")
public class AdminMetricsController {

    private final JobRepository jobRepository;
    private final MeterRegistry meterRegistry;

    public AdminMetricsController(JobRepository jobRepository,
                                  MeterRegistry meterRegistry) {
        this.jobRepository = jobRepository;
        this.meterRegistry = meterRegistry;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAdminMetrics() {
        long scheduledCount = jobRepository.countByStatus(JobStatus.SCHEDULED);

        // Custom gauge already registered, but send snapshot too
        Map<String, Object> body = Map.of(
                "scheduled_jobs_count", scheduledCount
        );

        return ResponseEntity.ok(body);
    }
}
