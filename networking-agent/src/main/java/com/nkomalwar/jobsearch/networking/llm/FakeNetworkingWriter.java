package com.nkomalwar.jobsearch.networking.llm;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.NetworkingWriter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, no-network {@link NetworkingWriter} for the default profile.
 *
 * <p>Writes one channel-appropriate draft per lead — a short LinkedIn connection note, or a
 * fuller email when the lead has an address — grounded in the company + role. Lets the whole
 * pipeline and the M5 UI exercise the outreach feature with no LLM runtime and no API key. The
 * drafts are intentionally template-y placeholders the human is meant to personalize before
 * sending (nothing is auto-sent — decision D3).</p>
 */
@Component
@Profile("!ollama & !anthropic & !openai")
public class FakeNetworkingWriter implements NetworkingWriter {

    @Override
    public OutreachResult draft(Job job, List<Contact> contacts, CandidateProfile profile) {
        String company = nullSafe(job.company(), "your team");
        String title = nullSafe(job.title(), "the role");

        List<OutreachMessage> messages = new ArrayList<>();
        for (Contact c : contacts) {
            if (c.email() != null && !c.email().isBlank()) {
                messages.add(emailDraft(c, company, title));
            } else {
                messages.add(linkedInDraft(c, company, title));
            }
        }
        return new OutreachResult(messages);
    }

    private OutreachMessage linkedInDraft(Contact c, String company, String title) {
        String body = ("Hi %s, I came across the %s role at %s and it lines up closely with my "
                + "background in building and leading backend platform teams. I'd love to connect "
                + "and learn more about what your team is working on. — [Your name]")
                .formatted(firstName(c.name()), title, company);
        return new OutreachMessage(c.name(), OutreachMessage.Channel.LINKEDIN, null, body);
    }

    private OutreachMessage emailDraft(Contact c, String company, String title) {
        String subject = "%s — strong fit for your team".formatted(title);
        String body = ("Hi %s,\n\nI'm reaching out about the %s role at %s. I've spent my career "
                + "building distributed, event-driven systems and leading engineering teams, and "
                + "the role reads like a great match.\n\nWould you be open to a short conversation? "
                + "I'd be glad to share how my experience maps to what you're building.\n\n"
                + "Best regards,\n[Your name]")
                .formatted(firstName(c.name()), title, company);
        return new OutreachMessage(c.name(), OutreachMessage.Channel.EMAIL, subject, body);
    }

    private String firstName(String name) {
        if (name == null || name.isBlank()) {
            return "there";
        }
        return name.split("\\s+")[0];
    }

    private String nullSafe(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }
}
