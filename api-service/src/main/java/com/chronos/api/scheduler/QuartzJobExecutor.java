package com.chronos.api.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.HashMap;
import java.util.Map;

public class QuartzJobExecutor implements Job {

    public static final String TOPIC_NAME = "chronos-execute-job";

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void execute(JobExecutionContext context) {
        JobKey jobKey = context.getJobDetail().getKey();
        String jobId = jobKey.getName(); // we use UUID string as name

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("jobId", jobId);
            String json = objectMapper.writeValueAsString(payload);

            ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC_NAME, jobId, json);
            kafkaTemplate.send(record);

        } catch (Exception e) {
            // For now just log; in real system you'd have proper logging
            System.err.println("Failed to publish job execution for jobId=" + jobId + ": " + e.getMessage());
        }
    }
}
