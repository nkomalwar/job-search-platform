package com.nkomalwar.jobsearch.tracker.kafka;

import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import com.nkomalwar.jobsearch.common.event.ContactsEnrichedEvent;
import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.JobDiscoveredEvent;
import com.nkomalwar.jobsearch.common.event.MarketSignalEvent;
import com.nkomalwar.jobsearch.common.event.OutreachDraftedEvent;
import com.nkomalwar.jobsearch.common.event.ResumeDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.tracker.service.AgentRunService;
import com.nkomalwar.jobsearch.tracker.service.MarketIntelService;
import com.nkomalwar.jobsearch.tracker.service.TrackerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * The tracker subscribes to every topic on the choreography and persists what it hears.
 * The domain listeners share the {@code tracker-service} consumer group; the telemetry
 * listener on {@code agent.runs} is separate so a slow/failed run write can never
 * back-pressure the domain flow.
 */
@Component
public class EventListeners {

    private static final Logger log = LoggerFactory.getLogger(EventListeners.class);

    private final TrackerService tracker;
    private final AgentRunService agentRuns;
    private final MarketIntelService marketIntel;

    public EventListeners(TrackerService tracker, AgentRunService agentRuns, MarketIntelService marketIntel) {
        this.tracker = tracker;
        this.agentRuns = agentRuns;
        this.marketIntel = marketIntel;
    }

    @KafkaListener(topics = Topics.JOBS_DISCOVERED, groupId = "tracker-service")
    public void onDiscovered(JobDiscoveredEvent event) {
        log.info("[tracker] jobs.discovered jobKey={}", event.jobKey());
        tracker.ingestDiscovered(event.job());
    }

    @KafkaListener(topics = Topics.JOBS_ANALYZED, groupId = "tracker-service")
    public void onAnalyzed(JobAnalyzedEvent event) {
        log.info("[tracker] jobs.analyzed jobKey={}", event.jobKey());
        tracker.ingestAnalyzed(event.job(), event.analysis());
    }

    @KafkaListener(topics = Topics.RESUME_DRAFTED, groupId = "tracker-service")
    public void onDrafted(ResumeDraftedEvent event) {
        log.info("[tracker] resume.drafted jobKey={}", event.jobKey());
        tracker.ingestDrafted(event.jobKey(), event.resumeMarkdown(), event.coverLetterMarkdown());
    }

    @KafkaListener(topics = Topics.CONTACTS_ENRICHED, groupId = "tracker-service")
    public void onContactsEnriched(ContactsEnrichedEvent event) {
        log.info("[tracker] contacts.enriched jobKey={} ({} leads)",
                event.jobKey(), event.contacts() == null ? 0 : event.contacts().size());
        tracker.ingestContacts(event.jobKey(), event.contacts());
    }

    @KafkaListener(topics = Topics.OUTREACH_DRAFTED, groupId = "tracker-service")
    public void onOutreachDrafted(OutreachDraftedEvent event) {
        log.info("[tracker] outreach.drafted jobKey={} ({} messages)",
                event.jobKey(), event.messages() == null ? 0 : event.messages().size());
        tracker.ingestOutreach(event.jobKey(), event.messages());
    }

    @KafkaListener(topics = Topics.MARKET_SIGNAL, groupId = "tracker-service")
    public void onMarketSignal(MarketSignalEvent event) {
        log.info("[tracker] market.signal jobKey={} seniority={} remote={}",
                event.jobKey(), event.signal().seniority(), event.signal().remotePolicy());
        marketIntel.ingest(event.job(), event.signal(), event.occurredAt());
    }

    @KafkaListener(topics = Topics.AGENT_RUNS, groupId = "tracker-agent-runs")
    public void onAgentRun(AgentRunEvent event) {
        log.info("[tracker] agent.runs agent={} phase={} status={} jobKey={}",
                event.agent(), event.phase(), event.status(), event.jobKey());
        agentRuns.ingest(event);
    }
}
