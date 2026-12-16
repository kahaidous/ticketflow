package com.ticketflow.paymentservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Access rules of payment-service. This service is called by booking-service, which forwards the token of the user.
 *
 * <ul>
 *   <li>Charging a payment or refunding it: CUSTOMER or ADMIN (a refund is triggered when a customer cancels).</li>
 *   <li>Listing all the payments: ADMIN only (it is a list of everybody's payments).</li>
 *   <li>Reading one payment: any authenticated user.</li>
 * </ul>
 * Known limit (course discussion): the service trusts the token of the end user. In production, service-to-service
 * calls would use their own identity (client_credentials grant, a "service account" in Keycloak).
 */
@Configuration
public class SecurityConfig {

    /**
     * The filter chain: stateless, no CSRF (token in a header), the rules above (the first matching rule wins),
     * and the JWT validation (signature, expiration, issuer) by the resource server.
     */
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/payments", "/api/payments/*/refund")
                                .hasAnyRole("CUSTOMER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/payments").hasRole("ADMIN")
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
