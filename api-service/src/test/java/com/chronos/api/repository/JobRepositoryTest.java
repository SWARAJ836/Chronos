package com.chronos.api.repository;

import com.chronos.api.model.Job;
import com.chronos.api.model.JobType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
public class JobRepositoryTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15")
            .withDatabaseName("chronos")
            .withUsername("chronos")
            .withPassword("chronos");

    @DynamicPropertySource
    static void setDatasourceProperties(DynamicPropertyRegistry registry) {
        // Let Spring Boot pick up the container's JDBC URL / credentials
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        // Allow Flyway to run migrations against this container
        registry.add("spring.flyway.enabled", () -> "true");
        // JPA create/validate strategy set to validate (Flyway prepares schema)
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private JobRepository jobRepository;

    @Test
    void saveAndFind() {
        Job j = new Job();
        j.setName("test-job");
        j.setType(JobType.ONE_TIME);
        jobRepository.save(j);

        List<Job> all = jobRepository.findAll();
        assertThat(all).isNotEmpty();
        assertThat(all.get(0).getName()).isEqualTo("test-job");
    }
}
