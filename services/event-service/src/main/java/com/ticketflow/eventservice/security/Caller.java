package com.ticketflow.eventservice.security;

import org.springframework.security.core.Authentication;

/**
 * Who is calling: the user id (the {@code sub} claim of the JWT) and whether the user is an ADMIN.
 *
 * <p>The controller builds it from the {@link Authentication} of the request, then passes it to the service,
 * so the business code does not depend on the web layer and is easy to test.
 */
public record Caller(String sub, boolean admin) {

    /**
     * Reads the caller from the security context of the current request.
     * For a JWT, {@code authentication.getName()} is the token subject ("sub").
     */
    public static Caller of(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new Caller(authentication.getName(), admin);
    }
}
