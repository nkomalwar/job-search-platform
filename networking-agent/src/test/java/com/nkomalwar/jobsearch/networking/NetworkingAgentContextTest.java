package com.nkomalwar.jobsearch.networking;

import com.nkomalwar.jobsearch.common.llm.NetworkingWriter;
import com.nkomalwar.jobsearch.networking.service.NetworkingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots the networking agent on the default profile; asserts the fake writer is wired. */
@SpringBootTest
class NetworkingAgentContextTest {

    @Autowired
    NetworkingService networkingService;

    @Autowired
    NetworkingWriter writer;

    @Test
    void contextLoadsWithFakeWriter() {
        assertThat(networkingService).isNotNull();
        assertThat(writer.getClass().getSimpleName()).isEqualTo("FakeNetworkingWriter");
    }
}
