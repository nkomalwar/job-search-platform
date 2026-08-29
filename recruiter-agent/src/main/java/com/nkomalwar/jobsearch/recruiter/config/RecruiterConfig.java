package com.nkomalwar.jobsearch.recruiter.config;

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

/** Shared beans for the recruiter agent: the candidate profile and an injectable clock. */
@Configuration
public class RecruiterConfig {

    private static final Logger log = LoggerFactory.getLogger(RecruiterConfig.class);

    @Bean
    CandidateProfile candidateProfile(
            @Value("${recruiter.profile-location:classpath:profile_context.md}") Resource profileResource) {
        try {
            String markdown = new String(profileResource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            log.info("[recruiter] loaded candidate profile ({} chars) from {}",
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
