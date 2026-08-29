package com.nkomalwar.jobsearch.resume.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.ResumeWriter;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Real {@link ResumeWriter} backed by Spring AI's {@link ChatClient}.
 *
 * <p>Active on any model profile ({@code ollama}, {@code anthropic}, {@code openai}). Uses
 * structured output into {@link ResumeDraft} so the model returns both documents as
 * separate Markdown fields in one call.</p>
 */
@Component
@Profile("ollama | anthropic | openai")
public class SpringAiResumeWriter implements ResumeWriter, UsageAware {

    private static final Logger log = LoggerFactory.getLogger(SpringAiResumeWriter.class);

    /** Token usage of the last call, per thread — read by the service right after write(). */
    private final ThreadLocal<LlmUsage> lastUsage = new ThreadLocal<>();

    private static final String SYSTEM_PROMPT = """
            You are an expert resume writer and career coach. Given a candidate profile, a
            specific job, and an analysis of fit, produce a tailored resume and a tailored
            cover letter, both in clean Markdown.
            - Emphasize the candidate's genuine, relevant experience for THIS role and stack.
            - Never fabricate experience, employers, dates, or credentials. Only reframe what
              the profile supports.
            - Address the analysis's missing skills honestly (transferable experience, not lies).
            - Keep the resume to one to two pages of Markdown; keep the cover letter concise.
            Return the two documents in the requested structured fields.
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
            Description:
            {description}

            ANALYSIS:
            Overall fit: {overall}/100. Priority: {priority}.
            Missing skills to address: {missingSkills}.
            Rationale: {rationale}

            Write the tailored resume and cover letter.
            """;

    private final ChatClient chatClient;

    public SpringAiResumeWriter(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public ResumeDraft write(Job job, AnalysisResult analysis, CandidateProfile profile) {
        log.info("[resume] drafting for jobKey={} via LLM", job.jobKey());
        lastUsage.remove();
        var responseEntity = chatClient.prompt()
                .user(u -> u.text(USER_PROMPT)
                        .param("profile", profile.markdown())
                        .param("company", nullSafe(job.company()))
                        .param("title", nullSafe(job.title()))
                        .param("location", nullSafe(job.location()))
                        .param("description", nullSafe(job.description()))
                        .param("overall", String.valueOf(analysis.overallScore()))
                        .param("priority", String.valueOf(analysis.priority()))
                        .param("missingSkills", String.join(", ", analysis.missingSkills()))
                        .param("rationale", nullSafe(analysis.rationale())))
                .call()
                .responseEntity(ResumeDraft.class);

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
