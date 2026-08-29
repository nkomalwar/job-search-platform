package com.nkomalwar.jobsearch.market.llm;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.MarketAnalyst;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Real {@link MarketAnalyst} backed by Spring AI's {@link ChatClient}.
 *
 * <p>Active on any model profile ({@code ollama}, {@code anthropic}, {@code openai}). Uses
 * structured output into {@link MarketSignal} so the model returns the extracted facts as a typed
 * record in one call.</p>
 *
 * <p>The system prompt keeps the model to <em>extraction</em>, not invention: report only what the
 * posting states, leave unknown fields null / UNKNOWN rather than guessing. This is a market read,
 * not candidate advice, so there is no candidate profile in the prompt.</p>
 */
@Component
@Profile("ollama | anthropic | openai")
public class SpringAiMarketAnalyst implements MarketAnalyst, UsageAware {

    private static final Logger log = LoggerFactory.getLogger(SpringAiMarketAnalyst.class);

    /** Token usage of the last call, per thread — read by the service right after analyze(). */
    private final ThreadLocal<LlmUsage> lastUsage = new ThreadLocal<>();

    private static final String SYSTEM_PROMPT = """
            You are a labour-market analyst. You read a single job posting and extract the market
            facts it contains — nothing about any specific candidate. Be an extractor, not a guesser.
            - technologies: concrete tools/languages/frameworks the posting asks for, as short
              normalized names (e.g. "Java", "Kafka", "Kubernetes"). Omit soft skills and buzzwords.
            - seniority: JUNIOR, MID, SENIOR, STAFF, PRINCIPAL, MANAGER, DIRECTOR, or UNKNOWN — the
              level the role sits at, inferred from title + responsibilities.
            - remotePolicy: REMOTE, HYBRID, ONSITE, or UNKNOWN — only what the posting states.
            - compensationMin / compensationMax: annual figures in whole units of the stated
              currency (e.g. 180000), or null if the posting gives no pay range.
            - compensationCurrency: the currency code for those figures ("USD", "EUR", …), or null.
            - summary: one short sentence describing the market signal of this role.
            If the posting does not state something, use null or UNKNOWN — do NOT infer or invent it.
            """;

    private static final String USER_PROMPT = """
            JOB POSTING:
            Company: {company}
            Title: {title}
            Location: {location}
            Description:
            {description}

            Extract the market signal.
            """;

    private final ChatClient chatClient;

    public SpringAiMarketAnalyst(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public MarketSignal analyze(Job job) {
        log.info("[market] extracting market signal jobKey={} via LLM", job.jobKey());
        lastUsage.remove();
        var responseEntity = chatClient.prompt()
                .user(u -> u.text(USER_PROMPT)
                        .param("company", nullSafe(job.company()))
                        .param("title", nullSafe(job.title()))
                        .param("location", nullSafe(job.location()))
                        .param("description", nullSafe(job.description())))
                .call()
                .responseEntity(MarketSignal.class);

        captureUsage(responseEntity.getResponse());
        return responseEntity.getEntity();
    }

    @Override
    public Optional<LlmUsage> lastUsage() {
        return Optional.ofNullable(lastUsage.get());
    }

    private void captureUsage(ChatResponse response) {
        if (response == null || response.getMetadata() == null || response.getMetadata().getUsage() == null) {
            return;
        }
        var usage = response.getMetadata().getUsage();
        int prompt = usage.getPromptTokens() == null ? 0 : usage.getPromptTokens().intValue();
        int completion = usage.getGenerationTokens() == null ? 0 : usage.getGenerationTokens().intValue();
        lastUsage.set(new LlmUsage(prompt, completion));
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }
}
