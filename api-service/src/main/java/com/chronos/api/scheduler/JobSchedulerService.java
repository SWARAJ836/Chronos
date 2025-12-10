package com.chronos.api.scheduler;

import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import com.chronos.api.model.JobType;
import com.chronos.api.repository.JobRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.quartz.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class JobSchedulerService {

    private final Scheduler scheduler;
    private final JobRepository jobRepository;

    public JobSchedulerService(Scheduler scheduler, JobRepository jobRepository) {
        this.scheduler = scheduler;
        this.jobRepository = jobRepository;
    }

    /**
     * On startup, re-register all active jobs.
     */
    @PostConstruct
    public void init() throws SchedulerException {
        List<Job> activeJobs = jobRepository.findByStatus(JobStatus.SCHEDULED);
        for (Job job : activeJobs) {
            try {
                schedule(job);
            } catch (Exception e) {
                System.err.println("Failed to schedule job " + job.getId() + " on startup: " + e.getMessage());
            }
        }
    }

    /**
     * Schedule or reschedule a job in Quartz based on its type and scheduleExpression.
     */
    @Transactional(readOnly = true)
    public void schedule(Job job) throws SchedulerException {
        if (job.getScheduleExpression() == null || job.getScheduleExpression().isBlank()) {
            // No schedule -> nothing to register
            return;
        }
        if (job.getStatus() != JobStatus.SCHEDULED) {
            // Only scheduled jobs get triggers
            unschedule(job.getId());
            return;
        }

        JobKey jobKey = quartzJobKey(job.getId());
        TriggerKey triggerKey = quartzTriggerKey(job.getId());

        JobDetail jobDetail = JobBuilder.newJob(QuartzJobExecutor.class)
                .withIdentity(jobKey)
                .storeDurably()
                .build();

        Trigger trigger = buildTrigger(job, triggerKey);

        // if trigger/job already exists, reschedule; else schedule new
        if (scheduler.checkExists(triggerKey)) {
            scheduler.rescheduleJob(triggerKey, trigger);
        } else if (scheduler.checkExists(jobKey)) {
            scheduler.scheduleJob(trigger);
        } else {
            scheduler.scheduleJob(jobDetail, trigger);
        }
    }

    /**
     * Unschedule a job (e.g., when cancelled or paused)
     */
    public void unschedule(UUID jobId) throws SchedulerException {
        TriggerKey triggerKey = quartzTriggerKey(jobId);
        scheduler.unscheduleJob(triggerKey);
        JobKey jobKey = quartzJobKey(jobId);
        scheduler.deleteJob(jobKey);
    }

    private JobKey quartzJobKey(UUID jobId) {
        return new JobKey(jobId.toString(), "jobs");
    }

    private TriggerKey quartzTriggerKey(UUID jobId) {
        return new TriggerKey(jobId.toString() + "-trigger", "jobs");
    }

    /**
     * Build a Quartz Trigger depending on JobType and scheduleExpression.
     *
     * ONE_TIME: scheduleExpression = ISO-8601 timestamp (e.g. 2025-12-10T10:00:00Z)
     * INTERVAL: scheduleExpression = interval in seconds (e.g. "60")
     * CRON    : scheduleExpression = cron expression ("0 0/5 * * * ?")
     */
    private Trigger buildTrigger(Job job, TriggerKey triggerKey) {
        JobType type = job.getType();
        String expr = job.getScheduleExpression();

        TriggerBuilder<Trigger> builder = TriggerBuilder.newTrigger()
                .withIdentity(triggerKey)
                .forJob(quartzJobKey(job.getId()));

        switch (type) {
            case ONE_TIME -> {
                Instant when = parseIsoInstant(expr);
                return builder
                        .startAt(Date.from(when))
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule().withRepeatCount(0))
                        .build();
            }
            case INTERVAL -> {
                int seconds = parseIntervalSeconds(expr);
                return builder
                        .startNow()
                        .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                                .withIntervalInSeconds(seconds)
                                .repeatForever())
                        .build();
            }
            case CRON -> {
                CronScheduleBuilder cron = CronScheduleBuilder.cronSchedule(expr);
                return builder
                        .withSchedule(cron)
                        .build();
            }
            default -> throw new IllegalArgumentException("Unsupported job type: " + type);
        }
    }

    private Instant parseIsoInstant(String expr) {
        try {
            // allow full ISO-8601 with offset
            return OffsetDateTime.parse(expr).toInstant();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid ONE_TIME scheduleExpression (expected ISO-8601). Got: " + expr);
        }
    }

    private int parseIntervalSeconds(String expr) {
        try {
            int seconds = Integer.parseInt(expr);
            if (seconds <= 0) {
                throw new IllegalArgumentException("INTERVAL scheduleExpression must be > 0 seconds");
            }
            return seconds;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid INTERVAL scheduleExpression (expected integer seconds). Got: " + expr);
        }
    }

    @PreDestroy
    public void shutdown() throws org.quartz.SchedulerException {
        System.out.println("Shutting down Quartz scheduler gracefully...");
        scheduler.shutdown(true);
    }
}
