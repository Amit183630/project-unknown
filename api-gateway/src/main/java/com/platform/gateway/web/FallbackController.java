package com.platform.gateway.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles Resilience4j circuit breaker fallbacks for ALL HTTP methods (GET, POST, PUT, PATCH, DELETE).
 */
@RestController
public class FallbackController {

    private final ProblemDetailWriter writer;

    public FallbackController(ProblemDetailWriter writer) {
        this.writer = writer;
    }

    @RequestMapping("/fallback/{service}")
    public ResponseEntity<ProblemDetail> fallback(@PathVariable String service) {
        ProblemDetail detail = writer.build(
                HttpStatus.SERVICE_UNAVAILABLE,
                "UPSTREAM_UNAVAILABLE",
                "Service '" + service + "' is temporarily unavailable. Please try again shortly."
        );
        detail.setProperty("service", service);
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(detail);
    }
}
