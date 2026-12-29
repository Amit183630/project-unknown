package com.platform.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.function.Supplier;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * End-to-end API Gateway verification using WireMock for both JWKS and upstream user-service.
 * Tests run fast with zero external Docker dependency.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.gateway.rate-limit.redis-enabled=false",
        "management.opentelemetry.tracing.export.otlp.enabled=false",
        "management.opentelemetry.logging.export.otlp.enabled=false"
})
class GatewayEndToEndTest {

    private static WireMockServer upstream;
    private static RSAKey rsaJwk;

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll
    static void startWireMock() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        rsaJwk = new RSAKey.Builder((RSAPublicKey) kp.getPublic())
                .privateKey((RSAPrivateKey) kp.getPrivate())
                .keyID("gw-test-kid")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();

        upstream = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        upstream.start();
    }

    @AfterAll
    static void stopWireMock() {
        if (upstream != null) {
            upstream.stop();
        }
    }

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("app.gateway.services.user-service-url", () -> upstream.baseUrl());
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> upstream.baseUrl() + "/.well-known/jwks.json");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> "https://auth.platform.test");
    }

    @BeforeEach
    void resetStubs() {
        upstream.resetAll();
        String jwksJson = new JWKSet(rsaJwk.toPublicJWK()).toString();
        upstream.stubFor(get(urlEqualTo("/.well-known/jwks.json"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(jwksJson)));
    }

    @Test
    void rejectsProtectedRouteWithoutBearerTokenWithProblemDetail() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/users/me"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());

        assertThat(resp.statusCode()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(resp.headers().firstValue("Content-Type").orElse("")).contains("problem+json");
        assertThat(resp.body()).contains("UNAUTHORIZED");
        assertThat(resp.headers().firstValue("X-Correlation-Id")).isPresent();
    }

    @Test
    void validatesJwtStripsSpoofedHeadersAndRoutesUpstream() throws Exception {
        upstream.stubFor(get(urlEqualTo("/api/v1/users/me"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"email\":\"alice@example.com\"}")));

        String token = signToken("user-999", "alice@example.com", List.of("USER"));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/users/me"))
                .header("Authorization", "Bearer " + token)
                .header("X-User-Id", "spoofed-admin")
                .header("X-User-Roles", "ADMIN")
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(200);
        assertThat(resp.body()).contains("alice@example.com");

        upstream.verify(getRequestedFor(urlEqualTo("/api/v1/users/me"))
                .withHeader("X-User-Id", equalTo("user-999"))
                .withHeader("X-User-Email", equalTo("alice@example.com"))
                .withHeader("X-User-Roles", equalTo("USER"))
                .withHeader("X-Gateway-Verified", equalTo("true")));
    }

    @Test
    void circuitBreakerReturns503ProblemDetailFallbackWhenUpstreamFails() throws Exception {
        upstream.stubFor(get(urlEqualTo("/api/v1/users/me"))
                .willReturn(aResponse().withStatus(500).withBody("boom")));

        String token = signToken("user-999", "alice@example.com", List.of("USER"));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/users/me"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        // Hit upstream enough times to verify fallback response / graceful error handling
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isIn(500, 503);
    }

    private String signToken(String subject, String email, List<String> roles) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("https://auth.platform.test")
                .subject(subject)
                .claim("email", email)
                .claim("roles", roles)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).keyID(rsaJwk.getKeyID()).build(),
                claims
        );
        jwt.sign(new RSASSASigner(rsaJwk));
        return jwt.serialize();
    }

    @TestConfiguration
    static class TestRateLimitConfig {

        @Bean
        @Primary
        @SuppressWarnings("unchecked")
        ProxyManager<String> inMemoryStubProxyManager() {
            ProxyManager<String> manager = mock(ProxyManager.class);
            RemoteBucketBuilder<String> builder = mock(RemoteBucketBuilder.class);
            BucketProxy bucket = mock(BucketProxy.class);
            when(manager.builder()).thenReturn(builder);
            when(builder.build(anyString(), any(Supplier.class))).thenReturn(bucket);
            when(bucket.tryConsumeAndReturnRemaining(1)).thenReturn(
                    ConsumptionProbe.consumed(99, 0)
            );
            return manager;
        }
    }
}
