package com.chronos.api.integration;

import com.chronos.api.model.Job;
import com.chronos.api.model.JobStatus;
import com.chronos.api.model.JobType;
import com.chronos.api.repository.JobRepository;
import com.chronos.api.scheduler.JobSchedulerService;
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

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class JobSchedulerKafkaIntegrationTest {

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobSchedulerService jobSchedulerService;

    // Use the same Kafka that your app uses (configured in application.yml)
    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    /**
     * End-to-end:
     *  - persist a job
     *  - schedule it (INTERVAL every 2 seconds)
     *  - wait until Quartz fires
     *  - assert we see a message on chronos-execute-job
     *
     * NOTE: Requires external Kafka running at spring.kafka.bootstrap-servers (docker-compose).
     */
    @Test
    @Timeout(30)
    void quartzShouldPublishToKafkaWhenJobFires() throws Exception {
        // 1) Create Kafka consumer pointed at external Kafka (infra-kafka-1)
        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps());
        consumer.subscribe(Collections.singletonList(QuartzJobExecutor.TOPIC_NAME));

        // 2) Create and save a job
        Job job = new Job();
        job.setName("it-quartz-kafka");
        job.setDescription("integration test - quartz -> kafka");
        job.setType(JobType.INTERVAL);
        job.setScheduleExpression("2"); // every 2 seconds
        job.setStatus(JobStatus.SCHEDULED);
        job = jobRepository.save(job);

        // 3) Schedule with Quartz
        jobSchedulerService.schedule(job);

        // 4) Wait for a message from Quartz-triggered execution
        boolean received = false;
        long end = System.currentTimeMillis() + 15_000; // up to 15s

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
                .as("Quartz should publish at least one message for job " + job.getId())
                .isTrue();
    }

    private Properties consumerProps() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "chronos-it-group-" + UUID.randomUUID());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "true");
        return props;
    }
}
