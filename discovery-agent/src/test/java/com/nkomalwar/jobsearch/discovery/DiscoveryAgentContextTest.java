package com.nkomalwar.jobsearch.discovery;

import com.nkomalwar.jobsearch.discovery.service.DiscoveryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the discovery agent's Spring context boots and wires its beans. Kafka producer
 * beans initialize lazily (no connection at startup), so no broker is needed here.
 */
@SpringBootTest
class DiscoveryAgentContextTest {

    @Autowired
    DiscoveryService discoveryService;

    @Test
    void contextLoads() {
        assertThat(discoveryService).isNotNull();
    }
}
