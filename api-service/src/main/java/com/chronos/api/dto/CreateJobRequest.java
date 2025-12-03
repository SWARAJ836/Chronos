package com.chronos.api.dto;

import com.chronos.api.model.JobType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public class CreateJobRequest {
    @NotBlank
    private String name;

    private String description;

    @NotNull
    private JobType type;

    private String scheduleExpression;

    @NotNull
    private Map<String, Object> payload;

    private Map<String, Object> retryPolicy;

    // Getters & setters

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public JobType getType() { return type; }
    public void setType(JobType type) { this.type = type; }

    public String getScheduleExpression() { return scheduleExpression; }
    public void setScheduleExpression(String scheduleExpression) { this.scheduleExpression = scheduleExpression; }

    public Map<String, Object> getPayload() { return payload; }
    public void setPayload(Map<String, Object> payload) { this.payload = payload; }

    public Map<String, Object> getRetryPolicy() { return retryPolicy; }
    public void setRetryPolicy(Map<String, Object> retryPolicy) { this.retryPolicy = retryPolicy; }
}
