package com.chronos.api.dto;

import java.util.Map;

public class UpdateJobRequest {
    private String scheduleExpression;
    private Map<String, Object> retryPolicy;
    private String status;

    public String getScheduleExpression() { return scheduleExpression; }
    public void setScheduleExpression(String scheduleExpression) { this.scheduleExpression = scheduleExpression; }

    public Map<String, Object> getRetryPolicy() { return retryPolicy; }
    public void setRetryPolicy(Map<String, Object> retryPolicy) { this.retryPolicy = retryPolicy; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
