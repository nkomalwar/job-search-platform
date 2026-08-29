-- V3: recruiter-intel enrichment columns on contact.
--
-- The `contact` table was provisioned in V1 (recruiter/hiring-manager leads) but only the
-- Recruiter Intel agent (added post-M5) populates it. It emits a confidence score and a
-- provenance note per lead, so add those two columns. The agent suggests role-based outreach
-- targets (human-in-the-loop, no scraping) — `name`/`role`/`linkedin_url` already cover that.

ALTER TABLE contact
    ADD COLUMN confidence INT  NOT NULL DEFAULT 0,
    ADD COLUMN source     TEXT;

-- Contacts are re-derived wholesale whenever a role is re-analyzed, so the tracker replaces a
-- job's contacts on each contacts.enriched (idempotent for at-least-once redelivery). The
-- per-job lookup/delete that replace uses is already served by idx_contact_job_id (V1).
