package com.chronos.worker.service;

import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class HttpExecutionService {

    private final RestTemplate restTemplate = new RestTemplate();

    public HttpResult executeHttpJob(Map<String, Object> payload) {
        String url = (String) payload.get("url");
        String method = (String) payload.getOrDefault("method", "GET");
        Object body = payload.get("body");

        HttpMethod httpMethod = HttpMethod.resolve(method.toUpperCase());
        if (httpMethod == null) {
            throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        }

        HttpEntity<Object> entity = new HttpEntity<>(body, new HttpHeaders());

        long start = System.currentTimeMillis();
        ResponseEntity<String> responseEntity = restTemplate.exchange(url, httpMethod, entity, String.class);
        long durationMs = System.currentTimeMillis() - start;

        HttpResult result = new HttpResult();
        result.setStatusCode(responseEntity.getStatusCodeValue());
        result.setBody(responseEntity.getBody());
        result.setDurationMs(durationMs);
        return result;
    }

    public static class HttpResult {
        private int statusCode;
        private String body;
        private long durationMs;

        public int getStatusCode() { return statusCode; }
        public void setStatusCode(int statusCode) { this.statusCode = statusCode; }

        public String getBody() { return body; }
        public void setBody(String body) { this.body = body; }

        public long getDurationMs() { return durationMs; }
        public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    }
}
