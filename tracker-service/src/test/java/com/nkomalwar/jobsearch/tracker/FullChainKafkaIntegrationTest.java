package com.nkomalwar.jobsearch.tracker;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.event.AgentRunEvent;
import com.nkomalwar.jobsearch.common.event.ContactsEnrichedEvent;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;
import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.JobDiscoveredEvent;
import com.nkomalwar.jobsearch.common.event.MarketSignalEvent;
import com.nkomalwar.jobsearch.common.event.OutreachDraftedEvent;
import com.nkomalwar.jobsearch.common.event.ResumeDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.tracker.service.AgentRunService;
import com.nkomalwar.jobsearch.tracker.service.JobQueryService;
import com.nkomalwar.jobsearch.tracker.service.MarketIntelService;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentMetricsView;
import com.nkomalwar.jobsearch.tracker.web.dto.AgentRunView;
import com.nkomalwar.jobsearch.tracker.web.dto.JobView;
import com.nkomalwar.jobsearch.tracker.web.dto.MarketIntelView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The M4 full-chain proof: publish the real domain events (discovered → analyzed → drafted)
 * plus the {@code agent.runs} telemetry onto real Kafka topics (embedded broker) and assert
 * the tracker's {@code @KafkaListener}s persist the entire graph into a real Postgres —
 * opportunity, analysis, draft artifacts, and the agent-run read model behind the M5
 * activity screen. This exercises serialization, listener wiring, idempotency, and the JPA
 * mappings together, which the direct-service {@link TrackerFlowIntegrationTest} does not.
 */
@SpringBootTest
@Testcontainers
@EmbeddedKafka(partitions = 1, topics = {
        Topics.JOBS_DISCOVERED, Topics.JOBS_ANALYZED, Topics.RESUME_DRAFTED,
        Topics.CONTACTS_ENRICHED, Topics.OUTREACH_DRAFTED, Topics.MARKET_SIGNAL, Topics.AGENT_RUNS
})
class FullChainKafkaIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        // Point every Kafka client at the embedded broker spun up by @EmbeddedKafka.
        registry.add("spring.kafka.bootstrap-servers", () -> System.getProperty("spring.embedded.kafka.brokers"));
        // Producer needs the JSON serializer to round-trip our event records with type headers.
        registry.add("spring.kafka.producer.key-serializer",
                () -> "org.apache.kafka.common.serialization.StringSerializer");
        registry.add("spring.kafka.producer.value-serializer",
                () -> "org.springframework.kafka.support.serializer.JsonSerializer");
    }

    @Autowired KafkaTemplate<String, Object> kafka;
    @Autowired JobQueryService jobQuery;
    @Autowired AgentRunService agentRuns;
    @Autowired MarketIntelService marketIntel;

    private static final String COMPANY = "Stripe";

    private static Job job() {
        return new Job(JobSource.GREENHOUSE, "9001", COMPANY, "Principal Backend Engineer",
                "Dubai, UAE", "https://boards.greenhouse.io/stripe/jobs/9001",
                "Design distributed payment systems.", Instant.parse("2026-07-22T00:00:00Z"));
    }

    private static AnalysisResult analysis() {
        return new AnalysisResult(90, 85, 80, List.of("Rust"), AnalysisResult.Priority.HIGH,
                "Excellent distributed-systems match.");
    }

    @Test
    void wholeGraphAndTelemetryPersistFromKafka() {
        Job job = job();
        String key = job.jobKey();
        Instant now = Instant.parse("2026-07-22T10:00:00Z");

        // Publish the domain flow keyed by jobKey (as the agents do). The three domain topics
        // have independent listener containers, so cross-topic ordering isn't guaranteed —
        // but the real pipeline is causal (resume.drafted is only emitted after analysis lands).
        // Stage the publishes the same way so the test mirrors production, not a race the
        // pipeline never actually hits.
        kafka.send(Topics.JOBS_DISCOVERED, key, JobDiscoveredEvent.of(job, now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.ok(key, "discovery", "publish", 12, null, now));

        // Wait until discovery lands before analyzing. The tracker consumes jobs.discovered and
        // jobs.analyzed on separate listener containers; staging the sends mirrors the live
        // pipeline (analysis is emitted only after discovery is processed) instead of forcing
        // a concurrent double-insert of the same job the real system never does.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(jobQuery.jobByKey(key)).get().extracting(JobView::stage).isEqualTo("DISCOVERED"));

        kafka.send(Topics.JOBS_ANALYZED, key, JobAnalyzedEvent.of(job, analysis(), now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.okWithUsage(
                key, "analysis", "score", 640, "llama3.1:8b", 900, 300, "score=90", now));

        // Wait until the job is analyzed before drafting — the causal precondition the resume
        // agent observes in the live system.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(jobQuery.jobByKey(key)).get().extracting(JobView::stage).isEqualTo("ANALYZED"));

        kafka.send(Topics.RESUME_DRAFTED, key,
                ResumeDraftedEvent.of(key, "# Resume\nExperienced.", "# Cover Letter\nDear team,", now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.okWithUsage(
                key, "resume", "draft", 820, "llama3.1:8b", 1100, 700, null, now));

        // The recruiter agent fans out from jobs.analyzed in parallel with the resume agent; its
        // leads are supplementary and don't advance the stage. Publish two, unsorted by confidence,
        // so we can also assert the read model returns them strongest-first.
        List<Contact> leads = List.of(
                new Contact("Technical Recruiter", "Technical Recruiter @ Stripe",
                        "https://www.linkedin.com/search/results/people/?keywords=stripe+recruiter",
                        null, 60, "Role-based lead."),
                new Contact("Engineering Hiring Manager", "Hiring Manager @ Stripe",
                        "https://www.linkedin.com/search/results/people/?keywords=stripe+hiring+manager",
                        null, 82, "Role-based lead."));
        kafka.send(Topics.CONTACTS_ENRICHED, key, ContactsEnrichedEvent.of(job, leads, now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.okWithUsage(
                key, "recruiter", "enrich", 210, "llama3.1:8b", 400, 150, null, now));

        // The networking agent sits one hop downstream of the recruiter (contacts.enriched →
        // outreach.drafted); its drafts are supplementary and don't advance the stage. One draft
        // per lead, mixed channels.
        List<OutreachMessage> outreach = List.of(
                new OutreachMessage("Engineering Hiring Manager", OutreachMessage.Channel.LINKEDIN,
                        null, "Hi — I lead backend platforms and your Principal role is a great fit."),
                new OutreachMessage("Technical Recruiter", OutreachMessage.Channel.EMAIL,
                        "Principal Backend Engineer — strong fit", "Hello,\n\nI'm reaching out about..."));
        kafka.send(Topics.OUTREACH_DRAFTED, key, OutreachDraftedEvent.of(key, outreach, now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.okWithUsage(
                key, "networking", "draft", 430, "llama3.1:8b", 600, 350, null, now));

        // The Market Intel agent fans out from jobs.discovered (candidate-agnostic) and writes into
        // its own standalone analytics read model — not the opportunity graph. One signal per posting.
        MarketSignal signal = new MarketSignal(
                List.of("Rust", "Kafka", "PostgreSQL"), MarketSignal.Seniority.PRINCIPAL,
                MarketSignal.RemotePolicy.HYBRID, 180000, 220000, "USD",
                "Principal backend role; distributed payments; hybrid in Dubai.");
        kafka.send(Topics.MARKET_SIGNAL, key, MarketSignalEvent.of(job, signal, now));
        kafka.send(Topics.AGENT_RUNS, key, AgentRunEvent.okWithUsage(
                key, "market-intel", "analyze", 260, "llama3.1:8b", 500, 120, null, now));

        // The listeners consume asynchronously — wait for the full graph to land.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            Optional<JobView> maybe = jobQuery.jobByKey(key);
            assertThat(maybe).isPresent();
            JobView view = maybe.get();
            assertThat(view.company()).isEqualTo(COMPANY);
            assertThat(view.stage()).isEqualTo("DRAFT_READY");
            assertThat(view.analysis()).isNotNull();
            assertThat(view.analysis().overallScore()).isEqualTo(analysis().overallScore());
            assertThat(view.analysis().missingSkills()).containsExactly("Rust");
            assertThat(view.artifacts()).hasSize(2);

            // Recruiter leads persisted and exposed strongest-first (confidence desc).
            assertThat(view.contacts()).hasSize(2);
            assertThat(view.contacts()).extracting(JobView.ContactView::name)
                    .containsExactly("Engineering Hiring Manager", "Technical Recruiter");
            assertThat(view.contacts().get(0).confidence()).isEqualTo(82);

            // Networking outreach drafts persisted (one per lead, mixed channels).
            assertThat(view.outreach()).hasSize(2);
            assertThat(view.outreach()).extracting(JobView.OutreachView::channel)
                    .containsExactlyInAnyOrder("LINKEDIN", "EMAIL");
            assertThat(view.outreach()).anyMatch(o -> "EMAIL".equals(o.channel()) && o.subject() != null);

            // Agent-run read model: the trace timeline for this jobKey has every step.
            List<AgentRunView> timeline = agentRuns.timeline(key);
            assertThat(timeline).extracting(AgentRunView::agent)
                    .containsExactlyInAnyOrder(
                            "discovery", "analysis", "resume", "recruiter", "networking", "market-intel");

            // Market Intel read model: the signal persisted and the aggregate rollup reflects it.
            MarketIntelView market = marketIntel.aggregate();
            assertThat(market.totalPostings()).isEqualTo(1);
            assertThat(market.topTechnologies()).extracting(MarketIntelView.TechDemand::technology)
                    .contains("Rust", "Kafka", "PostgreSQL");
            assertThat(market.seniorityDistribution())
                    .anyMatch(c -> c.label().equals("PRINCIPAL") && c.count() == 1);
            assertThat(market.remoteDistribution())
                    .anyMatch(c -> c.label().equals("HYBRID") && c.count() == 1);
            assertThat(market.hiringByCompany())
                    .anyMatch(c -> c.label().equals(COMPANY) && c.count() == 1);
            assertThat(market.compensation().postingsWithComp()).isEqualTo(1);
            assertThat(market.compensation().minAnnual()).isEqualTo(180000);
            assertThat(market.compensation().maxAnnual()).isEqualTo(220000);
            assertThat(market.compensation().currency()).isEqualTo("USD");

            // Per-agent metrics reflect the token usage carried on the runs.
            List<AgentMetricsView> metrics = agentRuns.metrics();
            AgentMetricsView analysisMetrics = metrics.stream()
                    .filter(m -> m.agent().equals("analysis")).findFirst().orElseThrow();
            assertThat(analysisMetrics.runs()).isEqualTo(1);
            assertThat(analysisMetrics.totalTokens()).isEqualTo(1200);
            assertThat(analysisMetrics.errors()).isZero();
        });
    }
}
