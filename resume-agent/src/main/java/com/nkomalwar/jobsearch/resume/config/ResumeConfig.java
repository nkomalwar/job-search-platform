package com.nkomalwar.jobsearch.resume.config;

import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

/** Shared beans for the resume agent: the candidate profile and an injectable clock. */
@Configuration
public class ResumeConfig {

    private static final Logger log = LoggerFactory.getLogger(ResumeConfig.class);

    @Bean
    CandidateProfile candidateProfile(
            @Value("${resume.profile-location:classpath:profile_context.md}") Resource profileResource) {
        try {
            String markdown = new String(profileResource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            log.info("[resume] loaded candidate profile ({} chars) from {}",
                    markdown.length(), profileResource.getDescription());
            return new CandidateProfile(markdown);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load candidate profile from " + profileResource, e);
        }
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
