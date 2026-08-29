package com.nkomalwar.jobsearch.recruiter.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.RecruiterEnricher;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Real {@link RecruiterEnricher} backed by Spring AI's {@link ChatClient}.
 *
 * <p>Active on any model profile ({@code ollama}, {@code anthropic}, {@code openai}). Uses
 * structured output into {@link EnrichmentResult} so the model returns the leads as a typed
 * list in one call.</p>
 *
 * <p>The system prompt hard-constrains the model to ToS-friendly, human-in-the-loop behaviour
 * (decision D3): suggest role-based targets + LinkedIn <em>search</em> angles, never fabricate
 * a specific person, profile URL, or email.</p>
 */
@Component
@Profile("ollama | anthropic | openai")
public class SpringAiRecruiterEnricher implements RecruiterEnricher, UsageAware {

    private static final Logger log = LoggerFactory.getLogger(SpringAiRecruiterEnricher.class);

    /** Token usage of the last call, per thread — read by the service right after enrich(). */
    private final ThreadLocal<LlmUsage> lastUsage = new ThreadLocal<>();

    private static final String SYSTEM_PROMPT = """
            You are a job-search outreach strategist. Given a company, a role, and the candidate's
            profile, suggest WHO the candidate should reach out to about this role and HOW.
            Hard rules:
            - Suggest role-based targets (e.g. "Engineering Hiring Manager", "Technical Recruiter",
              "VP of Engineering") relevant to THIS role and level.
            - Prefer a LinkedIn people-SEARCH URL as the starting point. Do NOT invent a specific
              person's name, a specific profile URL, or an email address. Leave email null unless
              it is a well-known public role alias.
            - confidence is 0-100: how likely this is a useful, real lead.
            - source: one short sentence on how you derived the lead.
            Return 1-3 leads, strongest first.
            """;

    private static final String USER_PROMPT = """
            CANDIDATE PROFILE (Markdown):
            ---
            {profile}
            ---

            JOB:
            Company: {company}
            Title: {title}
            Location: {location}

            ANALYSIS:
            Overall fit: {overall}/100. Priority: {priority}.

            Suggest who to reach out to for this role and how to find them.
            """;

    private final ChatClient chatClient;

    public SpringAiRecruiterEnricher(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public EnrichmentResult enrich(Job job, AnalysisResult analysis, CandidateProfile profile) {
        log.info("[recruiter] enriching jobKey={} via LLM", job.jobKey());
        lastUsage.remove();
        var responseEntity = chatClient.prompt()
                .user(u -> u.text(USER_PROMPT)
                        .param("profile", profile.markdown())
                        .param("company", nullSafe(job.company()))
                        .param("title", nullSafe(job.title()))
                        .param("location", nullSafe(job.location()))
                        .param("overall", String.valueOf(analysis.overallScore()))
                        .param("priority", String.valueOf(analysis.priority())))
                .call()
                .responseEntity(EnrichmentResult.class);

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
