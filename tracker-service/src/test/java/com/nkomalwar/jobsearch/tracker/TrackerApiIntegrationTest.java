package com.nkomalwar.jobsearch.tracker;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.repository.ArtifactRepository;
import com.nkomalwar.jobsearch.tracker.service.TrackerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the tracker's actual HTTP surface — GraphQL reads and REST mutations — over a real
 * Spring MVC context and Postgres. Proves the wiring the M5 SPA will consume: the schema
 * resolves, mutations flip state, and errors map to the right status.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureGraphQlTester
@Transactional   // each test rolls back so the shared Postgres stays isolated between methods
class TrackerApiIntegrationTest extends AbstractPostgresTest {

    @Autowired TrackerService tracker;
    @Autowired ArtifactRepository artifacts;
    @Autowired MockMvc mockMvc;
    @Autowired GraphQlTester graphQl;

    private static final Job JOB = new Job(JobSource.GREENHOUSE, "9001", "Databricks",
            "Staff Platform Engineer", "Amsterdam, NL", "https://example.com/9001",
            "Build the lakehouse control plane.", Instant.parse("2026-07-21T00:00:00Z"));

    @BeforeEach
    void seed() {
        tracker.ingestDiscovered(JOB);
        tracker.ingestAnalyzed(JOB, new AnalysisResult(90, 85, 70, List.of("Scala"),
                AnalysisResult.Priority.HIGH, "Excellent platform match."));
        tracker.ingestDrafted(JOB.jobKey(), "# Resume\nBody", "# Cover Letter\nBody");
    }

    @Test
    void graphQlJobsQueryReturnsNestedGraph() {
        graphQl.document("""
                        query {
                          jobs(page: 0, size: 10) {
                            jobKey
                            company
                            stage
                            analysis { overallScore priority missingSkills }
                            artifacts { kind status }
                          }
                        }
                        """)
                .execute()
                .path("jobs[0].company").entity(String.class).isEqualTo("Databricks")
                .path("jobs[0].stage").entity(String.class).isEqualTo("DRAFT_READY")
                .path("jobs[0].analysis.priority").entity(String.class).isEqualTo("HIGH")
                .path("jobs[0].artifacts").entityList(Object.class).hasSize(2);
    }

    @Test
    void graphQlJobByKeyReturnsSingleJob() {
        graphQl.document("query($k: String!) { job(jobKey: $k) { title } }")
                .variable("k", JOB.jobKey())
                .execute()
                .path("job.title").entity(String.class).isEqualTo("Staff Platform Engineer");
    }

    @Test
    void restApproveFlipsArtifactStatus() throws Exception {
        Long resumeId = resumeArtifactId();

        mockMvc.perform(post("/api/artifacts/{id}/approve", resumeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        assertThat(artifacts.findById(resumeId).orElseThrow().getStatus())
                .isEqualTo(ArtifactEntity.Status.APPROVED);
    }

    @Test
    void restEditReplacesContent() throws Exception {
        Long resumeId = resumeArtifactId();

        mockMvc.perform(post("/api/artifacts/{id}/edit", resumeId)
                        .contentType("application/json")
                        .content("{\"content\":\"# Edited resume\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("# Edited resume"));
    }

    @Test
    void restStageTransitionAdvancesApplication() throws Exception {
        mockMvc.perform(post("/api/jobs/{jobKey}/stage", JOB.jobKey())
                        .contentType("application/json")
                        .content("{\"stage\":\"APPLIED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("APPLIED"));
    }

    @Test
    void restUnknownArtifactReturns404() throws Exception {
        mockMvc.perform(post("/api/artifacts/{id}/approve", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    void restInvalidStageReturns400() throws Exception {
        mockMvc.perform(post("/api/jobs/{jobKey}/stage", JOB.jobKey())
                        .contentType("application/json")
                        .content("{\"stage\":\"NONSENSE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void digestEndpointRendersMarkdown() throws Exception {
        mockMvc.perform(get("/digest"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Staff Platform Engineer")));
    }

    private Long resumeArtifactId() {
        return artifacts.findByStatus(ArtifactEntity.Status.DRAFT).stream()
                .filter(a -> a.getKind() == ArtifactEntity.Kind.RESUME)
                .findFirst().orElseThrow().getId();
    }
}
