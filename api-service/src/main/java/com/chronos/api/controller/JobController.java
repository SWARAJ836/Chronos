package com.chronos.api.controller;

import com.chronos.api.dto.CreateJobRequest;
import com.chronos.api.dto.ExecutionResponseDto;
import com.chronos.api.dto.UpdateJobRequest;
import com.chronos.api.model.Execution;
import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import com.chronos.api.repository.ExecutionRepository;
import com.chronos.api.repository.JobRepository;
import com.chronos.api.scheduler.JobSchedulerService;
import com.chronos.api.scheduler.QuartzJobExecutor;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {

    private final JobRepository jobRepository;
    private final ExecutionRepository executionRepository;
    private final JobSchedulerService jobSchedulerService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public JobController(JobRepository jobRepository,
                         ExecutionRepository executionRepository,
                         JobSchedulerService jobSchedulerService,
                         KafkaTemplate<String, String> kafkaTemplate,
                         ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.jobSchedulerService = jobSchedulerService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    // -------------------------------------------------------------------------
    // CREATE
    // -------------------------------------------------------------------------

    @PostMapping
    public ResponseEntity<Job> createJob(@Valid @RequestBody CreateJobRequest req) {
        Job job = new Job();
        job.setName(req.getName());
        job.setDescription(req.getDescription());
        job.setType(req.getType());
        job.setScheduleExpression(req.getScheduleExpression());
        job.setPayload(req.getPayload());
        job.setRetryPolicy(req.getRetryPolicy());
        job.setStatus(JobStatus.SCHEDULED);

        Job saved = jobRepository.save(job);

        // Attempt to schedule (ONE_TIME / INTERVAL / CRON)
        try {
            jobSchedulerService.schedule(saved);
        } catch (Exception e) {
            // In a real system you'd use proper logging and maybe mark as FAILED/PAUSED
            System.err.println("Failed to schedule job after create (id="
                    + saved.getId() + "): " + e.getMessage());
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    // -------------------------------------------------------------------------
    // READ
    // -------------------------------------------------------------------------

    @GetMapping
    public ResponseEntity<Map<String, Object>> listJobs(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "owner", required = false) UUID ownerId,
            @RequestParam(name = "status", required = false) JobStatus status,
            @RequestParam(name = "type", required = false) com.chronos.api.model.JobType type,
            @RequestParam(name = "nextRunBefore", required = false) java.time.Instant nextRunBefore
    ) {
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(page, size);

        org.springframework.data.jpa.domain.Specification<Job> spec = (root, query, cb) -> cb.conjunction();

        if (ownerId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("ownerId"), ownerId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (type != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("type"), type));
        }
        if (nextRunBefore != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("nextRunAt"), nextRunBefore));
        }

        var pageResult = jobRepository.findAll(spec, pageable);

        Map<String, Object> body = new HashMap<>();
        body.put("content", pageResult.getContent());
        body.put("page", pageResult.getNumber());
        body.put("size", pageResult.getSize());
        body.put("totalElements", pageResult.getTotalElements());
        body.put("totalPages", pageResult.getTotalPages());

        return ResponseEntity.ok(body);
    }


    @GetMapping("/{id}")
    public ResponseEntity<Job> getJob(@PathVariable UUID id) {
        Optional<Job> opt = jobRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(opt.get());
    }

    // -------------------------------------------------------------------------
    // UPDATE / PATCH
    // -------------------------------------------------------------------------

    @PatchMapping("/{id}")
    public ResponseEntity<Job> updateJob(@PathVariable UUID id,
                                         @RequestBody UpdateJobRequest req) {
        Optional<Job> opt = jobRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Job job = opt.get();

        if (req.getScheduleExpression() != null) {
            job.setScheduleExpression(req.getScheduleExpression());
        }

        if (req.getRetryPolicy() != null) {
            job.setRetryPolicy(req.getRetryPolicy());
        }

        if (req.getStatus() != null) {
            try {
                JobStatus newStatus = JobStatus.valueOf(req.getStatus());
                job.setStatus(newStatus);
            } catch (IllegalArgumentException ex) {
                // This will be turned into a 400 by RestExceptionHandler
                throw new IllegalArgumentException("Invalid job status: " + req.getStatus());
            }
        }

        Job saved = jobRepository.save(job);

        // Update scheduler based on new status / schedule
        try {
            if (saved.getStatus() == JobStatus.SCHEDULED) {
                jobSchedulerService.schedule(saved);
            } else if (saved.getStatus() == JobStatus.PAUSED || saved.getStatus() == JobStatus.CANCELLED) {
                jobSchedulerService.unschedule(saved.getId());
            }
        } catch (Exception e) {
            System.err.println("Failed to update scheduler after job update (id="
                    + saved.getId() + "): " + e.getMessage());
        }

        return ResponseEntity.ok(saved);
    }

    // -------------------------------------------------------------------------
    // DELETE / CANCEL
    // -------------------------------------------------------------------------

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(@PathVariable UUID id) {
        Optional<Job> opt = jobRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Job job = opt.get();
        job.setStatus(JobStatus.CANCELLED);
        jobRepository.save(job);

        try {
            jobSchedulerService.unschedule(job.getId());
        } catch (Exception e) {
            System.err.println("Failed to unschedule job after delete (id="
                    + job.getId() + "): " + e.getMessage());
        }

        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // RUN NOW
    // -------------------------------------------------------------------------

    /**
     * Run-Now endpoint: publish an immediate execution command to Kafka,
     * independent of the regular schedule.
     */
    @PostMapping("/{id}/run-now")
    public ResponseEntity<Void> runNow(@PathVariable UUID id) {
        Optional<Job> opt = jobRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Job job = opt.get();

        try {
            Map<String, Object> event = new HashMap<>();
            event.put("jobId", job.getId().toString());
            String json = objectMapper.writeValueAsString(event);

            ProducerRecord<String, String> record =
                    new ProducerRecord<>(QuartzJobExecutor.TOPIC_NAME,
                            job.getId().toString(),
                            json);

            kafkaTemplate.send(record);
        } catch (Exception e) {
            // Let RestExceptionHandler turn this into a 500
            throw new RuntimeException("Failed to publish run-now event: " + e.getMessage(), e);
        }

        return ResponseEntity.accepted().build();
    }

    // -------------------------------------------------------------------------
    // EXECUTION HISTORY
    // -------------------------------------------------------------------------

    /**
     * Get execution history for a job (most recent first).
     */
    @GetMapping("/{id}/executions")
    public ResponseEntity<List<ExecutionResponseDto>> getExecutions(@PathVariable UUID id) {
        if (!jobRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        List<Execution> executions = executionRepository.findByJob_IdOrderByStartedAtDesc(id);

        List<ExecutionResponseDto> dtos = executions.stream().map(exec -> {
            ExecutionResponseDto dto = new ExecutionResponseDto();
            dto.setId(exec.getId());
            dto.setStartedAt(exec.getStartedAt());
            dto.setFinishedAt(exec.getFinishedAt());
            dto.setStatus(exec.getStatus());
            dto.setAttempt(exec.getAttempt());
            dto.setResponse(exec.getResponse());
            dto.setLogs(exec.getLogs());
            return dto;
        }).toList();

        return ResponseEntity.ok(dtos);
    }

}
