package com.nkomalwar.jobsearch.market;

import com.nkomalwar.jobsearch.common.llm.MarketAnalyst;
import com.nkomalwar.jobsearch.market.service.MarketService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots the market-intel agent on the default profile; asserts the fake analyst is wired. */
@SpringBootTest
class MarketIntelAgentContextTest {

    @Autowired
    MarketService marketService;

    @Autowired
    MarketAnalyst analyst;

    @Test
    void contextLoadsWithFakeAnalyst() {
        assertThat(marketService).isNotNull();
        assertThat(analyst.getClass().getSimpleName()).isEqualTo("FakeMarketAnalyst");
    }
}
