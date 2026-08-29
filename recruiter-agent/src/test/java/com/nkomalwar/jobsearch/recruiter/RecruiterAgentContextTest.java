package com.nkomalwar.jobsearch.recruiter;

import com.nkomalwar.jobsearch.common.llm.RecruiterEnricher;
import com.nkomalwar.jobsearch.recruiter.service.RecruiterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots the recruiter agent on the default profile; asserts the fake enricher is wired. */
@SpringBootTest
class RecruiterAgentContextTest {

    @Autowired
    RecruiterService recruiterService;

    @Autowired
    RecruiterEnricher enricher;

    @Test
    void contextLoadsWithFakeEnricher() {
        assertThat(recruiterService).isNotNull();
        assertThat(enricher.getClass().getSimpleName()).isEqualTo("FakeRecruiterEnricher");
    }
}
