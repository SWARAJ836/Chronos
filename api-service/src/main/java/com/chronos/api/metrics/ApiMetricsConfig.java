package com.chronos.api.metrics;

import com.chronos.api.model.JobStatus;
import com.chronos.api.repository.JobRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class ApiMetricsConfig {

    public ApiMetricsConfig(JobRepository jobRepository,
                            MeterRegistry meterRegistry) {
        Gauge.builder("chronos_scheduled_jobs_count",
                        jobRepository,
                        repo -> repo.countByStatus(JobStatus.SCHEDULED))
                .description("Number of jobs with status=SCHEDULED")
                .register(meterRegistry);
    }
}
