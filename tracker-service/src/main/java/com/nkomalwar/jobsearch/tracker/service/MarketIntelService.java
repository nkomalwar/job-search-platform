package com.nkomalwar.jobsearch.tracker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.tracker.domain.MarketSignalEntity;
import com.nkomalwar.jobsearch.tracker.repository.MarketSignalRepository;
import com.nkomalwar.jobsearch.tracker.web.dto.MarketIntelView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists {@code market.signal} into the standalone analytics read model and computes the
 * aggregate rollup that backs the M5 "Market" screen.
 *
 * <p>Idempotent on {@code jobKey}: at-least-once redelivery updates the existing row in place
 * (the {@code job_key} is unique, so a replace-entity would insert-before-delete and trip the
 * constraint — same lesson as {@code AnalysisEntity}). The rollup is computed in memory over all
 * rows; at portfolio scale that's simpler and clearer than SQL group-bys, and it lets us tally the
 * JSON technologies array without a join table.</p>
 */
@Service
public class MarketIntelService {

    private static final Logger log = LoggerFactory.getLogger(MarketIntelService.class);
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    /** How many technologies the "top technologies" chart shows. */
    private static final int TOP_TECH_LIMIT = 15;

    private final MarketSignalRepository signals;
    private final ObjectMapper objectMapper;

    public MarketIntelService(MarketSignalRepository signals, ObjectMapper objectMapper) {
        this.signals = signals;
        this.objectMapper = objectMapper;
    }

    /** Upsert the market signal for a posting (idempotent on jobKey). */
    @Transactional
    public void ingest(Job job, MarketSignal signal, Instant occurredAt) {
        String technologies = toJson(signal.technologies());
        MarketSignalEntity existing = signals.findByJobKey(job.jobKey()).orElse(null);
        if (existing == null) {
            signals.save(new MarketSignalEntity(
                    job.jobKey(), job.company(), job.title(), technologies,
                    nullSafe(signal.seniority()), nullSafe(signal.remotePolicy()),
                    signal.compensationMin(), signal.compensationMax(),
                    signal.compensationCurrency(), signal.summary(), occurredAt));
        } else {
            existing.update(job.company(), job.title(), technologies,
                    nullSafe(signal.seniority()), nullSafe(signal.remotePolicy()),
                    signal.compensationMin(), signal.compensationMax(),
                    signal.compensationCurrency(), signal.summary(), occurredAt);
        }
        log.info("[tracker] persisted market.signal jobKey={} seniority={} remote={}",
                job.jobKey(), signal.seniority(), signal.remotePolicy());
    }

    /** The aggregate market rollup across every posting with a signal. */
    @Transactional(readOnly = true)
    public MarketIntelView aggregate() {
        List<MarketSignalEntity> all = signals.findAllByOrderByOccurredAtDesc();

        Map<String, Long> techCounts = new LinkedHashMap<>();
        Map<String, Long> seniorityCounts = new LinkedHashMap<>();
        Map<String, Long> remoteCounts = new LinkedHashMap<>();
        Map<String, Long> companyCounts = new LinkedHashMap<>();

        long compCount = 0;
        long sumMin = 0;
        long sumMax = 0;
        Integer minSeen = null;
        Integer maxSeen = null;
        Map<String, Long> currencyCounts = new LinkedHashMap<>();

        for (MarketSignalEntity s : all) {
            for (String tech : fromJson(s.getTechnologies())) {
                techCounts.merge(tech, 1L, Long::sum);
            }
            seniorityCounts.merge(s.getSeniority().name(), 1L, Long::sum);
            remoteCounts.merge(s.getRemotePolicy().name(), 1L, Long::sum);
            if (s.getCompany() != null && !s.getCompany().isBlank()) {
                companyCounts.merge(s.getCompany(), 1L, Long::sum);
            }
            if (s.getCompensationMin() != null && s.getCompensationMax() != null) {
                compCount++;
                sumMin += s.getCompensationMin();
                sumMax += s.getCompensationMax();
                minSeen = minSeen == null ? s.getCompensationMin() : Math.min(minSeen, s.getCompensationMin());
                maxSeen = maxSeen == null ? s.getCompensationMax() : Math.max(maxSeen, s.getCompensationMax());
                if (s.getCompensationCurrency() != null) {
                    currencyCounts.merge(s.getCompensationCurrency(), 1L, Long::sum);
                }
            }
        }

        MarketIntelView.CompensationStats comp = new MarketIntelView.CompensationStats(
                compCount,
                minSeen,
                maxSeen,
                compCount == 0 ? null : (int) (sumMin / compCount),
                compCount == 0 ? null : (int) (sumMax / compCount),
                dominant(currencyCounts));

        return new MarketIntelView(
                all.size(),
                topTech(techCounts),
                counts(seniorityCounts),
                counts(remoteCounts),
                counts(companyCounts),
                comp);
    }

    private List<MarketIntelView.TechDemand> topTech(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_TECH_LIMIT)
                .map(e -> new MarketIntelView.TechDemand(e.getKey(), e.getValue()))
                .toList();
    }

    /** Label→count buckets, most-frequent first (ties broken alphabetically for stable output). */
    private List<MarketIntelView.Count> counts(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new MarketIntelView.Count(e.getKey(), e.getValue()))
                .toList();
    }

    private String dominant(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .max(Comparator.comparingLong(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private MarketSignal.Seniority nullSafe(MarketSignal.Seniority s) {
        return s == null ? MarketSignal.Seniority.UNKNOWN : s;
    }

    private MarketSignal.RemotePolicy nullSafe(MarketSignal.RemotePolicy r) {
        return r == null ? MarketSignal.RemotePolicy.UNKNOWN : r;
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    private List<String> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (JsonProcessingException e) {
            return new ArrayList<>();
        }
    }
}
