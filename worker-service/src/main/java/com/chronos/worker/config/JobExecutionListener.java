package com.chronos.worker.kafka;

import com.chronos.worker.service.JobExecutionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class JobExecutionListener {

    private final JobExecutionService jobExecutionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JobExecutionListener(JobExecutionService jobExecutionService) {
        this.jobExecutionService = jobExecutionService;
    }

    @KafkaListener(topics = "chronos-execute-job", containerFactory = "kafkaListenerContainerFactory")
    public void onMessage(ConsumerRecord<String, String> record, Acknowledgment ack) {
        String key = record.key();
        String value = record.value();

        try {
            UUID jobId = UUID.fromString(key != null ? key : extractJobId(value));
            int attempt = extractAttempt(value);

            jobExecutionService.handleExecution(jobId, attempt, value);
            ack.acknowledge();
        } catch (Exception e) {
            // Poison message: can't even parse / route
            System.err.println("Failed to process message from chronos-execute-job: " + e.getMessage());
            ack.acknowledge(); // avoid infinite loop; DLQ is handled in JobExecutionService
        }
    }

    private String extractJobId(String json) throws Exception {
        JsonNode node = objectMapper.readTree(json);
        if (node.has("jobId")) {
            return node.get("jobId").asText();
        }
        throw new IllegalArgumentException("Message has no jobId field");
    }

    private int extractAttempt(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node.has("attempt")) {
                return node.get("attempt").asInt(1);
            }
        } catch (Exception ignored) {}
        return 1;
    }
}
