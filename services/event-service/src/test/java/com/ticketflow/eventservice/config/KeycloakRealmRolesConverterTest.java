package com.ticketflow.eventservice.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakRealmRolesConverterTest {

    private final KeycloakRealmRolesConverter converter = new KeycloakRealmRolesConverter();

    private static Jwt jwt(Map<String, Object> claims) {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("salma")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
                .claims(c -> c.putAll(claims)).build();
    }

    @Test
    void realmRolesBecomeRolePrefixedAuthorities() {
        Jwt jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("CUSTOMER", "offline_access"))));

        assertThat(converter.convert(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_CUSTOMER", "ROLE_offline_access");
    }

    @Test
    void tokenWithoutRealmAccessHasNoAuthority() {
        assertThat(converter.convert(jwt(Map.of("scope", "openid")))).isEmpty();
    }
}
