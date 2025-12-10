package com.chronos.worker.service;

import com.chronos.worker.model.Execution;
import com.chronos.worker.model.Job;
import com.chronos.worker.model.JobStatus;
import com.chronos.worker.model.JobType;
import com.chronos.worker.repository.ExecutionRepository;
import com.chronos.worker.repository.JobRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class JobExecutionService {

    private static final String DLQ_TOPIC = "chronos-execute-job-dlq";

    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;
    private final HttpExecutionService httpExecutionService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public JobExecutionService(JobRepository jobRepository,
                               ExecutionRepository executionRepository,
                               HttpExecutionService httpExecutionService,
                               KafkaTemplate<String, String> kafkaTemplate) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.httpExecutionService = httpExecutionService;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Transactional
    public void handleExecution(UUID jobId, int attempt, String rawMessageJson) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            // Send to DLQ since job metadata is missing
            kafkaTemplate.send(DLQ_TOPIC, jobId.toString(), rawMessageJson);
            return;
        }

        Execution execution = new Execution();
        execution.setJob(job);
        execution.setAttempt(attempt);
        execution.setStartedAt(Instant.now());
        execution.setStatus("RUNNING");

        Map<String, Object> response = new HashMap<>();
        String logs;

        boolean success = false;

        try {
            if (job.getPayload() == null || job.getPayload().isEmpty()) {
                throw new IllegalArgumentException("Job payload is empty");
            }

            String type = (String) job.getPayload().get("type");
            if ("HTTP".equalsIgnoreCase(type)) {
                HttpExecutionService.HttpResult result = httpExecutionService.executeHttpJob(job.getPayload());
                response.put("statusCode", result.getStatusCode());
                response.put("body", result.getBody());
                response.put("durationMs", result.getDurationMs());
                logs = "HTTP job executed with status " + result.getStatusCode();
                success = (result.getStatusCode() >= 200 && result.getStatusCode() < 300);
            } else {
                throw new IllegalArgumentException("Unsupported job payload type: " + type);
            }
        } catch (Exception e) {
            logs = "Execution failed: " + e.getMessage();
            response.put("error", e.getMessage());
        }

        execution.setFinishedAt(Instant.now());
        execution.setResponse(response);
        execution.setLogs(logs);
        execution.setStatus(success ? "COMPLETED" : "FAILED");

        executionRepository.save(execution);

        // Update job status for ONE_TIME jobs on success
        if (success && job.getType() == JobType.ONE_TIME) {
            job.setStatus(JobStatus.COMPLETED);
            jobRepository.save(job);
        }

        // Retry logic
        if (!success) {
            int maxAttempts = getMaxAttempts(job);
            long baseDelayMs = getBaseDelayMs(job);

            if (attempt < maxAttempts) {
                long delayMs = (long) (baseDelayMs * Math.pow(2, attempt - 1)); // exponential
                scheduleRetry(jobId, attempt + 1, rawMessageJson, delayMs);
            } else {
                // Exhausted attempts → send to DLQ
                kafkaTemplate.send(DLQ_TOPIC, jobId.toString(), rawMessageJson);
                job.setStatus(JobStatus.FAILED);
                jobRepository.save(job);
            }
        }
    }

    private int getMaxAttempts(Job job) {
        Map<String, Object> retry = job.getRetryPolicy();
        if (retry == null) return 3;
        Object attempts = retry.get("attempts");
        if (attempts instanceof Number n) {
            return n.intValue();
        }
        return 3;
    }

    private long getBaseDelayMs(Job job) {
        Map<String, Object> retry = job.getRetryPolicy();
        if (retry == null) return 1000;
        Object baseMs = retry.get("baseMs");
        if (baseMs instanceof Number n) {
            return n.longValue();
        }
        return 1000;
    }

    private void scheduleRetry(UUID jobId, int nextAttempt, String rawMessageJson, long delayMs) {
        new Thread(() -> {
            try {
                Thread.sleep(delayMs);
                // Simple retry republish: include attempt in payload for worker to read
                kafkaTemplate.send("chronos-execute-job", jobId.toString(),
                        "{\"jobId\":\"" + jobId + "\",\"attempt\":" + nextAttempt + "}");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }
}
