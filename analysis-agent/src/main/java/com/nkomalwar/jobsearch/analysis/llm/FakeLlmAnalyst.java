package com.nkomalwar.jobsearch.analysis.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.LlmAnalyst;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic, no-network implementation of {@link LlmAnalyst}.
 *
 * <p>Active on the default profile (i.e. whenever the {@code ollama}/hosted profiles are
 * off), so the whole pipeline runs and tests end-to-end with no LLM runtime and no API
 * key. Scores are derived from cheap keyword heuristics over the job title/description vs
 * the candidate's target roles and skills — realistic enough to exercise thresholds,
 * priorities, and the downstream resume agent without pretending to be a real model.</p>
 */
@Component
@Profile("!ollama & !anthropic & !openai")
public class FakeLlmAnalyst implements LlmAnalyst {

    // Signal keywords for a strong senior/leadership backend fit, aligned with the profile.
    private static final List<String> SENIORITY_TERMS =
            List.of("principal", "staff", "lead", "manager", "architect", "head of");
    private static final List<String> SKILL_TERMS =
            List.of("java", "kotlin", "spring", "microservice", "distributed", "kafka",
                    "aws", "graphql", "postgres", "redis", "event-driven");
    private static final List<String> RELOCATION_TERMS =
            List.of("dubai", "uae", "abu dhabi", "netherlands", "germany", "ireland",
                    "relocation", "visa", "sponsorship", "europe", "emea");

    @Override
    public AnalysisResult analyze(Job job, CandidateProfile profile) {
        String haystack = (nullSafe(job.title()) + " " + nullSafe(job.description()) + " "
                + nullSafe(job.location())).toLowerCase(Locale.ROOT);

        int seniorityFit = scoreByTerms(haystack, SENIORITY_TERMS, 55, 15);
        int resumeFit = scoreByTerms(haystack, SKILL_TERMS, 40, 8);
        int relocation = scoreByTerms(haystack, RELOCATION_TERMS, 30, 12);

        List<String> missing = new ArrayList<>();
        for (String skill : List.of("terraform", "kubernetes", "go")) {
            if (!haystack.contains(skill)) {
                missing.add(skill);
            }
        }

        AnalysisResult result = new AnalysisResult(
                resumeFit, seniorityFit, relocation, missing, AnalysisResult.Priority.LOW,
                "Heuristic (fake) analysis: scored on keyword overlap with target roles and skills.");
        // Re-derive priority from the blended score for internal consistency.
        return new AnalysisResult(resumeFit, seniorityFit, relocation, missing,
                priorityFor(result.overallScore()), result.rationale());
    }

    private int scoreByTerms(String haystack, List<String> terms, int base, int perHit) {
        int score = base;
        for (String term : terms) {
            if (haystack.contains(term)) {
                score += perHit;
            }
        }
        return Math.min(100, score);
    }

    private AnalysisResult.Priority priorityFor(int overall) {
        if (overall >= 80) return AnalysisResult.Priority.HIGH;
        if (overall >= 65) return AnalysisResult.Priority.MEDIUM;
        if (overall >= 45) return AnalysisResult.Priority.LOW;
        return AnalysisResult.Priority.SKIP;
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }
}
