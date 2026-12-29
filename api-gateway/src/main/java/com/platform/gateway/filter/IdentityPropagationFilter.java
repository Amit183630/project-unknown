package com.platform.gateway.filter;

import com.platform.gateway.context.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Strips any client-spoofed identity headers (X-User-*, X-Gateway-Verified) and injects
 * trusted headers derived solely from the cryptographically verified JWT principal.
 */
public class IdentityPropagationFilter extends OncePerRequestFilter {

    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_EMAIL_HEADER = "X-User-Email";
    public static final String USER_ROLES_HEADER = "X-User-Roles";
    public static final String GATEWAY_VERIFIED_HEADER = "X-Gateway-Verified";

    private static final Set<String> STRIPPED_HEADERS = Set.of(
            USER_ID_HEADER.toLowerCase(),
            USER_EMAIL_HEADER.toLowerCase(),
            USER_ROLES_HEADER.toLowerCase(),
            GATEWAY_VERIFIED_HEADER.toLowerCase()
    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Map<String, String> injected = new HashMap<>();

        String correlationId = RequestContext.correlationId();
        if (correlationId != null) {
            injected.put(CorrelationIdFilter.CORRELATION_ID_HEADER.toLowerCase(), correlationId);
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof Jwt jwt) {
            injected.put(USER_ID_HEADER.toLowerCase(), jwt.getSubject());
            String email = jwt.getClaimAsString("email");
            if (email != null) {
                injected.put(USER_EMAIL_HEADER.toLowerCase(), email);
            }
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles != null && !roles.isEmpty()) {
                injected.put(USER_ROLES_HEADER.toLowerCase(), String.join(",", roles));
            }
            injected.put(GATEWAY_VERIFIED_HEADER.toLowerCase(), "true");
        }

        filterChain.doFilter(new HeaderMutatingRequestWrapper(request, STRIPPED_HEADERS, injected), response);
    }

    private static final class HeaderMutatingRequestWrapper extends HttpServletRequestWrapper {

        private final Set<String> stripped;
        private final Map<String, String> injected;

        HeaderMutatingRequestWrapper(HttpServletRequest request, Set<String> stripped, Map<String, String> injected) {
            super(request);
            this.stripped = stripped;
            this.injected = injected;
        }

        @Override
        public String getHeader(String name) {
            String lower = name.toLowerCase();
            if (injected.containsKey(lower)) {
                return injected.get(lower);
            }
            if (stripped.contains(lower)) {
                return null;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            String lower = name.toLowerCase();
            if (injected.containsKey(lower)) {
                return Collections.enumeration(List.of(injected.get(lower)));
            }
            if (stripped.contains(lower)) {
                return Collections.emptyEnumeration();
            }
            return super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            Enumeration<String> original = super.getHeaderNames();
            Set<String> blocked = new HashSet<>(stripped);
            while (original.hasMoreElements()) {
                String n = original.nextElement();
                if (!blocked.contains(n.toLowerCase())) {
                    names.add(n);
                }
            }
            names.addAll(injected.keySet());
            return Collections.enumeration(names);
        }
    }
}
