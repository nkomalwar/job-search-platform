package com.nkomalwar.jobsearch.analysis;

import com.nkomalwar.jobsearch.analysis.service.AnalysisService;
import com.nkomalwar.jobsearch.common.llm.LlmAnalyst;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the analysis agent on the default profile and asserts the fake analyst is the
 * active {@link LlmAnalyst} — i.e. the context works with no Ollama and no API key.
 */
@SpringBootTest
class AnalysisAgentContextTest {

    @Autowired
    AnalysisService analysisService;

    @Autowired
    LlmAnalyst analyst;

    @Test
    void contextLoadsWithFakeAnalyst() {
        assertThat(analysisService).isNotNull();
        assertThat(analyst.getClass().getSimpleName()).isEqualTo("FakeLlmAnalyst");
    }
}
