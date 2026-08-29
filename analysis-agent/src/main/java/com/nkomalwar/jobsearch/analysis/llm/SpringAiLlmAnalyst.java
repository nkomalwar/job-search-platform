package com.nkomalwar.jobsearch.analysis.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmAnalyst;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Real {@link LlmAnalyst} backed by Spring AI's {@link ChatClient}.
 *
 * <p>Active on any hosted/local model profile ({@code ollama}, {@code anthropic},
 * {@code openai}) — the concrete provider is chosen by which model auto-config is on the
 * classpath + profile, never by this class. That is the provider-abstraction seam: this
 * code is identical across providers.</p>
 *
 * <p>Uses Spring AI structured output ({@code .entity(AnalysisResult.class)}) so the model
 * is steered to return JSON matching our record and we get a typed object back — no manual
 * parsing.</p>
 */
@Component
@Profile("ollama | anthropic | openai")
public class SpringAiLlmAnalyst implements LlmAnalyst, UsageAware {

    private static final Logger log = LoggerFactory.getLogger(SpringAiLlmAnalyst.class);

    /** Token usage of the last call, per thread — read by the service right after analyze(). */
    private final ThreadLocal<LlmUsage> lastUsage = new ThreadLocal<>();

    private static final String SYSTEM_PROMPT = """
            You are a senior technical recruiter and career strategist. You score how well a
            job matches a specific candidate. Be calibrated and honest — do not inflate scores.
            All scores are integers from 0 to 100.
            - resumeFitScore: overlap between the candidate's skills/experience and the role.
            - seniorityFitScore: alignment of the role's level with the candidate's target seniority.
            - relocationLikelihood: how likely the role supports the candidate's desired
              visa/relocation (higher if the location matches target regions or mentions sponsorship).
            - missingSkills: concrete skills the JD requires that the candidate lacks or under-emphasizes.
            - priority: HIGH, MEDIUM, LOW, or SKIP — the overall recommendation.
            - rationale: one or two sentences explaining the scores.
            """;

    private static final String USER_PROMPT = """
            CANDIDATE PROFILE (Markdown):
            ---
            {profile}
            ---

            JOB POSTING:
            Company: {company}
            Title: {title}
            Location: {location}
            Description:
            {description}

            Score this opportunity for the candidate.
            """;

    private final ChatClient chatClient;

    public SpringAiLlmAnalyst(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public AnalysisResult analyze(Job job, CandidateProfile profile) {
        log.info("[analysis] scoring jobKey={} via LLM", job.jobKey());
        lastUsage.remove();
        // responseEntity gives us both the parsed record AND the ChatResponse, so we can read
        // token usage for cost attribution without a second call.
        var responseEntity = chatClient.prompt()
                .user(u -> u.text(USER_PROMPT)
                        .param("profile", profile.markdown())
                        .param("company", nullSafe(job.company()))
                        .param("title", nullSafe(job.title()))
                        .param("location", nullSafe(job.location()))
                        .param("description", nullSafe(job.description())))
                .call()
                .responseEntity(AnalysisResult.class);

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
