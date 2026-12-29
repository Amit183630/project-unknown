package com.platform.gateway.context;

import org.jspecify.annotations.Nullable;

/**
 * Java 25 ScopedValue-backed request context for virtual-thread gateway pipelines.
 */
public final class RequestContext {

    public static final ScopedValue<RequestMetadata> CURRENT = ScopedValue.newInstance();

    private RequestContext() {
    }

    public static @Nullable String correlationId() {
        return CURRENT.isBound() ? CURRENT.get().correlationId() : null;
    }

    public static @Nullable String clientIp() {
        return CURRENT.isBound() ? CURRENT.get().clientIp() : null;
    }

    public record RequestMetadata(String correlationId, @Nullable String clientIp) {
    }
}
