package com.ticketflow.eventservice.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Turns the Keycloak realm roles of a token into Spring authorities.
 *
 * <p>Keycloak puts the roles in the claim {@code realm_access.roles} (for example ["CUSTOMER"]),
 * while Spring looks in the claim {@code scope} by default. Each role gets the {@code ROLE_} prefix,
 * which is the convention that makes {@code hasRole("ORGANIZER")} work.
 */
public class KeycloakRealmRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
