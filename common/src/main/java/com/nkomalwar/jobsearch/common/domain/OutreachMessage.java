package com.nkomalwar.jobsearch.common.domain;

/**
 * A drafted outreach message the candidate could send to one suggested {@link Contact} about a
 * role. Produced by the Networking agent from the recruiter leads + the candidate profile.
 *
 * <p>Human-in-the-loop (decision D3): this is only a <em>draft</em> for the human to review,
 * personalize, and send themselves — nothing is ever sent automatically, and no LinkedIn/email
 * automation is involved.</p>
 *
 * @param contactName who the message is addressed to (matches a {@link Contact#name()})
 * @param channel     the outreach channel this draft is written for
 * @param subject     subject line — used for {@link Channel#EMAIL}, null for a LinkedIn note
 * @param body        the message body (plain text / light Markdown), ready to personalize
 */
public record OutreachMessage(
        String contactName,
        Channel channel,
        String subject,
        String body
) {

    /** Where an outreach draft is meant to be sent — shapes tone and length. */
    public enum Channel {
        /** A short LinkedIn connection note / InMail (no subject, tight character budget). */
        LINKEDIN,
        /** A longer email with a subject line. */
        EMAIL
    }
}
