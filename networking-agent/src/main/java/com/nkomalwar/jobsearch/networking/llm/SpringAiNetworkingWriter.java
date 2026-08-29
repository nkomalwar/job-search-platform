package com.nkomalwar.jobsearch.networking.llm;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmUsage;
import com.nkomalwar.jobsearch.common.llm.NetworkingWriter;
import com.nkomalwar.jobsearch.common.llm.UsageAware;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Real {@link NetworkingWriter} backed by Spring AI's {@link ChatClient}.
 *
 * <p>Active on any model profile ({@code ollama}, {@code anthropic}, {@code openai}). Uses
 * structured output into {@link OutreachResult} so the model returns all drafts as a typed list
 * in one call.</p>
 *
 * <p>The system prompt keeps the model honest and human-in-the-loop (decision D3): draft
 * genuine, specific messages grounded in the candidate profile, but never claim the message was
 * or will be sent, and never fabricate facts about the candidate.</p>
 */
@Component
@Profile("ollama | anthropic | openai")
public class SpringAiNetworkingWriter implements NetworkingWriter, UsageAware {

    private static final Logger log = LoggerFactory.getLogger(SpringAiNetworkingWriter.class);

    /** Token usage of the last call, per thread — read by the service right after draft(). */
    private final ThreadLocal<LlmUsage> lastUsage = new ThreadLocal<>();

    private static final String SYSTEM_PROMPT = """
            You are an outreach copywriter helping a job candidate contact people about a role.
            For each lead you are given, write one short, specific, professional outreach message.
            Hard rules:
            - Ground every message in the candidate's real profile — never invent experience,
              titles, or achievements the profile does not support.
            - contactName MUST match the lead's name exactly.
            - channel is LINKEDIN or EMAIL. For a lead with an email, prefer EMAIL and include a
              concise subject line. For a lead without one, use LINKEDIN and leave subject null;
              keep a LinkedIn note under ~300 characters.
            - Write a draft the human will personalize and send THEMSELVES. Do not claim the
              message has been or will be sent. No links, no attachments.
            Return one message per lead, in the same order.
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

            LEADS (write one message to each, in order):
            {leads}
            """;

    private final ChatClient chatClient;

    public SpringAiNetworkingWriter(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public OutreachResult draft(Job job, List<Contact> contacts, CandidateProfile profile) {
        log.info("[networking] drafting outreach jobKey={} for {} leads via LLM",
                job.jobKey(), contacts.size());
        lastUsage.remove();
        var responseEntity = chatClient.prompt()
                .user(u -> u.text(USER_PROMPT)
                        .param("profile", profile.markdown())
                        .param("company", nullSafe(job.company()))
                        .param("title", nullSafe(job.title()))
                        .param("location", nullSafe(job.location()))
                        .param("leads", formatLeads(contacts)))
                .call()
                .responseEntity(OutreachResult.class);

        captureUsage(responseEntity.getResponse());
        return responseEntity.getEntity();
    }

    @Override
    public Optional<LlmUsage> lastUsage() {
        return Optional.ofNullable(lastUsage.get());
    }

    private String formatLeads(List<Contact> contacts) {
        return contacts.stream()
                .map(c -> "- name: %s | role: %s | email: %s".formatted(
                        nullSafe(c.name()), nullSafe(c.title()),
                        c.email() == null ? "(none)" : c.email()))
                .collect(Collectors.joining("\n"));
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
