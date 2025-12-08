package com.chronos.api.integration;

import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import com.chronos.api.model.JobType;
import com.chronos.api.repository.JobRepository;
import com.chronos.api.scheduler.QuartzJobExecutor;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.net.URI;
import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobRunNowKafkaIntegrationTest {

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private TestRestTemplate restTemplate;

    // Same Kafka as application.yml (e.g. localhost:9092 -> infra-kafka-1)
    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    /**
     * End-to-end:
     *  - create a job in the DB
     *  - call POST /api/v1/jobs/{id}/run-now
     *  - ensure a message is published to chronos-execute-job with key == jobId
     */
    @Test
    @Timeout(30)
    void runNowEndpointShouldPublishToKafka() throws Exception {
        // 1) Create Kafka consumer
        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps());
        consumer.subscribe(Collections.singletonList(QuartzJobExecutor.TOPIC_NAME));

        // 2) Persist a job (status SCHEDULED, type ONE_TIME)
        Job job = new Job();
        job.setName("it-run-now-job");
        job.setDescription("integration test - run-now -> kafka");
        job.setType(JobType.ONE_TIME);
        // scheduleExpression is irrelevant for run-now
        job.setScheduleExpression(null);
        job.setStatus(JobStatus.SCHEDULED);
        job = jobRepository.save(job);

        // 3) Call run-now endpoint
        URI uri = URI.create("/api/v1/jobs/" + job.getId() + "/run-now");
        ResponseEntity<Void> response = restTemplate.postForEntity(uri, null, Void.class);

        assertThat(response.getStatusCode())
                .as("run-now endpoint should return 202 ACCEPTED")
                .isEqualTo(HttpStatus.ACCEPTED);

        // 4) Poll Kafka for a message with key == jobId
        boolean received = false;
        long end = System.currentTimeMillis() + 15_000; // wait up to 15s

        while (System.currentTimeMillis() < end && !received) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> record : records) {
                if (record.key() != null && record.key().equals(job.getId().toString())) {
                    received = true;
                    break;
                }
            }
        }

        consumer.close();

        assertThat(received)
                .as("run-now should publish at least one message for job " + job.getId())
                .isTrue();
    }

    private Properties consumerProps() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "chronos-run-now-it-" + UUID.randomUUID());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "true");
        return props;
    }
}
