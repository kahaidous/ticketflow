package com.ticketflow.bookingservice.security;

import org.springframework.security.core.Authentication;

/**
 * Who is calling: the user id (the {@code sub} claim of the JWT) and whether the user is an ADMIN.
 * The controller builds it from the {@link Authentication}; the service uses it for the ownership checks.
 */
public record Caller(String sub, boolean admin) {

    /** For a JWT, {@code authentication.getName()} is the token subject ("sub"). */
    public static Caller of(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new Caller(authentication.getName(), admin);
    }
}
