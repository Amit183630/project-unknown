package com.platform.user.common.context;

import org.jspecify.annotations.Nullable;

/**
 * Immutable, leak-free per-request context built on Java 25 Scoped Values (JEP 506),
 * replacing ThreadLocal for virtual-thread workloads.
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

    public static @Nullable String userAgent() {
        return CURRENT.isBound() ? CURRENT.get().userAgent() : null;
    }

    public record RequestMetadata(
            String correlationId,
            @Nullable String clientIp,
            @Nullable String userAgent
    ) {
    }
}
