package com.ticketflow.bookingservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;


/**
 * Access rules of booking-service. The URL rules only check the ROLE; "whose booking is it?" is checked in
 * BookingService (the owner is the "sub" of the token).
 *
 * <ul>
 *   <li>Booking an event: CUSTOMER only.</li>
 *   <li>Reading, paying or cancelling a booking: any authenticated user, then the service checks that the booking
 *       is his (an ADMIN may touch any booking).</li>
 *   <li>Actuator (except the health probe): ADMIN only.</li>
 * </ul>
 * The first rule that matches wins, so the order matters.
 */
@Configuration
public class SecurityConfig {

    /**
     * The filter chain: stateless (no session cookie), no CSRF (the token travels in a header, not in a cookie),
     * the access rules above, and the JWT validation (signature, expiration, issuer) done by the resource server.
     */
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/bookings").hasRole("CUSTOMER")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(keycloakConverter())));
        return http.build();
    }

    /** Tells Spring where the roles are: in the Keycloak claim realm_access.roles, not in "scope". */
    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRolesConverter());
        return converter;
    }
}
