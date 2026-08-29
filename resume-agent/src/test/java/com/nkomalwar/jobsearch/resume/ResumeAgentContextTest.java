package com.nkomalwar.jobsearch.resume;

import com.nkomalwar.jobsearch.common.llm.ResumeWriter;
import com.nkomalwar.jobsearch.resume.service.ResumeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots the resume agent on the default profile; asserts the fake writer is wired. */
@SpringBootTest
class ResumeAgentContextTest {

    @Autowired
    ResumeService resumeService;

    @Autowired
    ResumeWriter writer;

    @Test
    void contextLoadsWithFakeWriter() {
        assertThat(resumeService).isNotNull();
        assertThat(writer.getClass().getSimpleName()).isEqualTo("FakeResumeWriter");
    }
}
