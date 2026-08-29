package com.nkomalwar.jobsearch.common.llm;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;

import java.util.List;

/**
 * Domain port for the "draft outreach messages to these leads" capability.
 *
 * <p>Mirrors {@link ResumeWriter} / {@link RecruiterEnricher}: the networking agent depends on
 * this port, and the Spring AI adapter lives in the networking-agent module. Provider choice
 * stays a configuration concern.</p>
 */
public interface NetworkingWriter {

    /**
     * Draft personalized outreach messages for a set of suggested leads on one opportunity.
     *
     * @param job      the role the outreach is about (company + title give the message its hook)
     * @param contacts the recruiter leads to write to
     * @param profile  the candidate's master profile (grounds the message in real experience)
     * @return the drafted messages (never auto-sent; always for human review)
     */
    OutreachResult draft(Job job, List<Contact> contacts, CandidateProfile profile);

    /**
     * The messages produced by the writer.
     *
     * @param messages one or more drafts (typically one per contact, may vary by channel)
     */
    record OutreachResult(List<OutreachMessage> messages) {
    }
}
