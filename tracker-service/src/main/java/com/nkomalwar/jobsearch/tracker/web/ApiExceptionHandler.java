package com.nkomalwar.jobsearch.tracker.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.NoSuchElementException;

/**
 * Maps the review layer's domain exceptions onto HTTP status codes for the REST surface.
 * A missing artifact/application → 404; an unknown stage name (from {@code Stage.valueOf}) → 400.
 * Uses RFC 7807 {@link ProblemDetail} so the SPA gets a consistent error body.
 */
@RestControllerAdvice(assignableTypes = ReviewController.class)
public class ApiExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail onNotFound(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail onBadRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
