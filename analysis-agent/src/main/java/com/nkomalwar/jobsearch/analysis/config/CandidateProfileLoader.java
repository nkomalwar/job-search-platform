package com.nkomalwar.jobsearch.analysis.config;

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

/**
 * Loads the candidate profile once at startup and exposes it as a {@link CandidateProfile}
 * bean for the analyst to reason against.
 *
 * <p>Source is configurable via {@code analysis.profile-location} (a Spring resource
 * location) so it can point at the repo's {@code profiles/profile_context.md} in dev or a
 * mounted file in a container. Falls back to a classpath copy for tests.</p>
 */
@Configuration
public class CandidateProfileLoader {

    private static final Logger log = LoggerFactory.getLogger(CandidateProfileLoader.class);

    @Bean
    CandidateProfile candidateProfile(
            @Value("${analysis.profile-location:classpath:profile_context.md}") Resource profileResource) {
        try {
            String markdown = new String(profileResource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            log.info("[analysis] loaded candidate profile ({} chars) from {}",
                    markdown.length(), profileResource.getDescription());
            return new CandidateProfile(markdown);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load candidate profile from " + profileResource, e);
        }
    }
}
