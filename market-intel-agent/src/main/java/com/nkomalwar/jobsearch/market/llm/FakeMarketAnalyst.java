package com.nkomalwar.jobsearch.market.llm;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.llm.MarketAnalyst;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, no-network {@link MarketAnalyst} for the default profile.
 *
 * <p>Reads the market signal out of a posting with simple, explainable heuristics — keyword
 * scanning for technologies, title keywords for seniority, location/description keywords for
 * remote policy, and a currency-aware regex for compensation ranges. It is intentionally shallow
 * (a real LLM does far better), but it's fully deterministic so the whole pipeline, the tracker's
 * aggregate read model, and the M5 UI can be exercised with no LLM runtime and no API key.</p>
 */
@Component
@Profile("!ollama & !anthropic & !openai")
public class FakeMarketAnalyst implements MarketAnalyst {

    /** Technologies we recognize, mapped from a lower-case match token to a normalized label. */
    private static final Map<String, String> TECH_VOCAB = new LinkedHashMap<>();

    static {
        TECH_VOCAB.put("java", "Java");
        TECH_VOCAB.put("kotlin", "Kotlin");
        TECH_VOCAB.put("python", "Python");
        TECH_VOCAB.put("go ", "Go");
        TECH_VOCAB.put("golang", "Go");
        TECH_VOCAB.put("typescript", "TypeScript");
        TECH_VOCAB.put("javascript", "JavaScript");
        TECH_VOCAB.put("react", "React");
        TECH_VOCAB.put("spring", "Spring");
        TECH_VOCAB.put("kafka", "Kafka");
        TECH_VOCAB.put("kubernetes", "Kubernetes");
        TECH_VOCAB.put("k8s", "Kubernetes");
        TECH_VOCAB.put("docker", "Docker");
        TECH_VOCAB.put("aws", "AWS");
        TECH_VOCAB.put("gcp", "GCP");
        TECH_VOCAB.put("azure", "Azure");
        TECH_VOCAB.put("terraform", "Terraform");
        TECH_VOCAB.put("postgres", "PostgreSQL");
        TECH_VOCAB.put("postgresql", "PostgreSQL");
        TECH_VOCAB.put("mysql", "MySQL");
        TECH_VOCAB.put("mongodb", "MongoDB");
        TECH_VOCAB.put("redis", "Redis");
        TECH_VOCAB.put("graphql", "GraphQL");
        TECH_VOCAB.put("grpc", "gRPC");
    }

    /**
     * Matches a compensation range: "$180,000 - $220,000", "USD 180k–220k", "€90k to €120k",
     * "180000-220000", etc. Each side is captured whole (with its comma/k) and normalized by
     * {@link #parseAmount(String)}.
     */
    private static final Pattern COMP_RANGE = Pattern.compile(
            "(?i)(?:\\$|€|£|usd|eur|gbp)?\\s*(\\d{2,3}(?:,\\d{3})?k?|\\d{4,7})\\s*(?:-|–|to)\\s*"
                    + "(?:\\$|€|£|usd|eur|gbp)?\\s*(\\d{2,3}(?:,\\d{3})?k?|\\d{4,7})");

    @Override
    public MarketSignal analyze(Job job) {
        String haystack = ((nullSafe(job.title()) + " " + nullSafe(job.description())).toLowerCase())
                .replaceAll("[^a-z0-9$€£,%\\-–\\s]", " ");

        List<String> technologies = new ArrayList<>();
        for (Map.Entry<String, String> e : TECH_VOCAB.entrySet()) {
            if (haystack.contains(e.getKey()) && !technologies.contains(e.getValue())) {
                technologies.add(e.getValue());
            }
        }

        MarketSignal.Seniority seniority = seniorityOf(nullSafe(job.title()).toLowerCase());
        MarketSignal.RemotePolicy remote = remoteOf(
                (nullSafe(job.location()) + " " + nullSafe(job.description())).toLowerCase());
        int[] comp = compensationOf(nullSafe(job.description()));

        String summary = "%s role%s; %s.".formatted(
                seniority.name().toLowerCase(),
                technologies.isEmpty() ? "" : " emphasizing " + String.join(", ", technologies.subList(0, Math.min(3, technologies.size()))),
                remote.name().toLowerCase());

        return new MarketSignal(
                technologies,
                seniority,
                remote,
                comp == null ? null : comp[0],
                comp == null ? null : comp[1],
                comp == null ? null : "USD",
                summary);
    }

    private MarketSignal.Seniority seniorityOf(String title) {
        if (title.contains("director") || title.contains("vp") || title.contains("head of")) {
            return MarketSignal.Seniority.DIRECTOR;
        }
        if (title.contains("manager") || title.contains("lead")) {
            return MarketSignal.Seniority.MANAGER;
        }
        if (title.contains("principal")) {
            return MarketSignal.Seniority.PRINCIPAL;
        }
        if (title.contains("staff")) {
            return MarketSignal.Seniority.STAFF;
        }
        if (title.contains("senior") || title.contains("sr.") || title.contains("sr ")) {
            return MarketSignal.Seniority.SENIOR;
        }
        if (title.contains("junior") || title.contains("jr.") || title.contains("intern") || title.contains("graduate")) {
            return MarketSignal.Seniority.JUNIOR;
        }
        if (title.contains("engineer") || title.contains("developer")) {
            return MarketSignal.Seniority.MID;
        }
        return MarketSignal.Seniority.UNKNOWN;
    }

    private MarketSignal.RemotePolicy remoteOf(String text) {
        if (text.contains("hybrid")) {
            return MarketSignal.RemotePolicy.HYBRID;
        }
        if (text.contains("remote")) {
            return MarketSignal.RemotePolicy.REMOTE;
        }
        if (text.contains("on-site") || text.contains("onsite") || text.contains("in office")
                || text.contains("in-office")) {
            return MarketSignal.RemotePolicy.ONSITE;
        }
        return MarketSignal.RemotePolicy.UNKNOWN;
    }

    /** Returns {min, max} in whole units, or null if no range is stated. */
    private int[] compensationOf(String description) {
        Matcher m = COMP_RANGE.matcher(description);
        if (!m.find()) {
            return null;
        }
        int low = parseAmount(m.group(1));
        int high = parseAmount(m.group(2));
        if (high < low) {
            int t = low;
            low = high;
            high = t;
        }
        return new int[]{low, high};
    }

    /** Normalize one captured figure to whole units: "180k"→180000, "180,000"→180000, "180000"→180000. */
    private int parseAmount(String token) {
        String t = token.toLowerCase().replace(",", "").trim();
        boolean thousands = t.endsWith("k");
        if (thousands) {
            t = t.substring(0, t.length() - 1);
        }
        int n = Integer.parseInt(t);
        // A bare 2-3 digit figure in a salary range ("180") is understood as thousands.
        if (thousands || n < 1000) {
            n *= 1000;
        }
        return n;
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }
}
