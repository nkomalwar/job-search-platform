package com.nkomalwar.jobsearch.tracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M0 smoke test: boots the full tracker Spring context against a real Postgres and asserts
 * the Flyway V1 migration applied — i.e. all six tables exist. This is the check that the
 * hand-written schema is valid, since it never runs during a plain {@code mvn install}.
 *
 * <p>Kafka is not required: the tracker has no {@code @KafkaListener} beans yet in M0, so
 * the broker connection is never established during context startup.</p>
 */
@SpringBootTest
@Testcontainers
class TrackerContextSmokeTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        // Don't attempt a Kafka connection during the test.
        registry.add("spring.kafka.bootstrap-servers", () -> "localhost:59092");
    }

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayMigrationCreatesAllTables() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String.class);

        assertThat(tables).contains("company", "job", "analysis", "artifact", "application", "contact");
    }
}
