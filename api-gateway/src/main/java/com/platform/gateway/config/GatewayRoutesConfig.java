package com.platform.gateway.config;

import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.filter.CircuitBreakerFilterFunctions;
import org.springframework.cloud.gateway.server.mvc.filter.RetryFilterFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.function.RequestPredicates;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.Set;
import java.util.concurrent.Executors;

import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;

/**
 * Declarative functional routes for Spring Cloud Gateway Server WebMVC + Java 25 Virtual Threads.
 *
 * Adding a future product microservice (e.g. order-service at :8082):
 * 1. Add its URL to GatewayProperties.Services and application.yml
 * 2. Add a Resilience4j circuitbreaker instance (e.g. orderServiceCB)
 * 3. Define a RouterFunction bean matching /api/v1/orders/** with uri(), circuitBreaker(), and safe GET retry()
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RestClient.Builder gatewayRestClientBuilder(GatewayProperties props) {
        HttpClient jdkClient = HttpClient.newBuilder()
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .connectTimeout(props.timeouts().connect())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(jdkClient);
        requestFactory.setReadTimeout(props.timeouts().read());
        return RestClient.builder().requestFactory(requestFactory);
    }

    @Bean
    public RouterFunction<ServerResponse> userServiceJwksRoute(GatewayProperties props) {
        return route("user-service-jwks")
                .route(RequestPredicates.path("/.well-known/jwks.json"), http())
                .before(BeforeFilterFunctions.uri(props.services().userServiceUrl()))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("userServiceCB", URI.create("forward:/fallback/user-service")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> userServiceAuthRoute(GatewayProperties props) {
        return route("user-service-auth")
                .route(RequestPredicates.path("/api/v1/auth/**"), http())
                .before(BeforeFilterFunctions.uri(props.services().userServiceUrl()))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("userServiceCB", URI.create("forward:/fallback/user-service")))
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> userServiceApiRoute(GatewayProperties props) {
        return route("user-service-api")
                .route(RequestPredicates.path("/api/v1/users/**"), http())
                .before(BeforeFilterFunctions.uri(props.services().userServiceUrl()))
                // Retry strictly safe idempotent HTTP methods on transient upstream errors
                .filter(RetryFilterFunctions.retry(config -> config
                        .setRetries(2)
                        .setMethods(Set.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS))))
                .filter(CircuitBreakerFilterFunctions.circuitBreaker("userServiceCB", URI.create("forward:/fallback/user-service")))
                .build();
    }
}
