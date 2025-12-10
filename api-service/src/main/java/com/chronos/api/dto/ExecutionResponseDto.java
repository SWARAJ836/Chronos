package com.chronos.api.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public class ExecutionResponseDto {

    private UUID id;
    private Instant startedAt;
    private Instant finishedAt;
    private String status;
    private Integer attempt;
    private Map<String, Object> response;
    private String logs;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getAttempt() { return attempt; }
    public void setAttempt(Integer attempt) { this.attempt = attempt; }

    public Map<String, Object> getResponse() { return response; }
    public void setResponse(Map<String, Object> response) { this.response = response; }

    public String getLogs() { return logs; }
    public void setLogs(String logs) { this.logs = logs; }
}
