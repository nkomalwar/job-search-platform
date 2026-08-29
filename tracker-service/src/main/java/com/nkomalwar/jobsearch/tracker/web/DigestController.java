package com.nkomalwar.jobsearch.tracker.web;

import com.nkomalwar.jobsearch.tracker.service.DigestService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the daily digest as Markdown — the interim review surface until the M5 SPA. The user
 * chose a REST endpoint returning Markdown, so this streams {@code text/markdown} that email,
 * a terminal, or a note app can render directly.
 */
@RestController
public class DigestController {

    private final DigestService digest;

    public DigestController(DigestService digest) {
        this.digest = digest;
    }

    @GetMapping(value = "/digest", produces = "text/markdown;charset=UTF-8")
    public String digest() {
        return digest.renderMarkdown();
    }
}
