package com.chronos.api.controller;

import com.chronos.api.dto.CreateJobRequest;
import com.chronos.api.dto.UpdateJobRequest;
import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import com.chronos.api.repository.JobRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {

    private final JobRepository jobRepository;
    private final ObjectMapper objectMapper;

    public JobController(JobRepository jobRepository, ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<Job> createJob(@Valid @RequestBody CreateJobRequest req) {
        Job job = new Job();
        job.setName(req.getName());
        job.setDescription(req.getDescription());
        job.setType(req.getType());
        job.setScheduleExpression(req.getScheduleExpression());
        try {
            job.setPayload(objectMapper.writeValueAsString(req.getPayload()));
            if (req.getRetryPolicy() != null) {
                job.setRetryPolicy(objectMapper.writeValueAsString(req.getRetryPolicy()));
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize payload");
        }
        job.setStatus(JobStatus.SCHEDULED);

        Job saved = jobRepository.save(job);
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @GetMapping
    public List<Job> listJobs() {
        return jobRepository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Job> getJob(@PathVariable UUID id) {
        return jobRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Job> updateJob(@PathVariable UUID id, @RequestBody UpdateJobRequest req) {
        return jobRepository.findById(id).map(job -> {
            if (req.getScheduleExpression() != null) job.setScheduleExpression(req.getScheduleExpression());
            if (req.getRetryPolicy() != null) {
                try { job.setRetryPolicy(objectMapper.writeValueAsString(req.getRetryPolicy())); } catch(Exception ex){}
            }
            if (req.getStatus() != null) {
                try { job.setStatus(JobStatus.valueOf(req.getStatus())); } catch(Exception ex){}
            }
            Job saved = jobRepository.save(job);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Object> deleteJob(@PathVariable UUID id) {
        return jobRepository.findById(id)
                .map(job -> {
                    job.setStatus(JobStatus.CANCELLED);
                    jobRepository.save(job);
                    return ResponseEntity.noContent().build();            // ResponseEntity<Void>
                })
                .orElse(ResponseEntity.notFound().<Object>build());         // explicit type parameter
    }

//

}
