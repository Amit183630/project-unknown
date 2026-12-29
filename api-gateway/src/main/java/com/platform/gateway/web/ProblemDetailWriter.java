package com.platform.gateway.web;

import com.platform.gateway.context.RequestContext;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;

/**
 * Builds and writes RFC 9457 ProblemDetail JSON responses consistently from both
 * controllers and Servlet security/rate-limit filters using Jackson 3.
 */
@Component
public class ProblemDetailWriter {

    private final JsonMapper jsonMapper;

    public ProblemDetailWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public ProblemDetail build(HttpStatus status, String code, String message) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setType(URI.create("https://errors.platform.local/" + code.toLowerCase().replace('_', '-')));
        detail.setTitle(status.getReasonPhrase());
        detail.setProperty("code", code);
        detail.setProperty("timestamp", Instant.now());
        String correlationId = RequestContext.correlationId();
        if (correlationId != null) {
            detail.setProperty("correlationId", correlationId);
        }
        return detail;
    }

    public void write(HttpServletResponse response, HttpStatus status, String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), build(status, code, message));
    }
}
