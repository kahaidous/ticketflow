package com.ticketflow.apigateway.config;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Security of the gateway (WebFlux, so the "reactive" classes). The gateway is the FIRST line of defence: it rejects
 * the requests without a valid token before they reach a service. It is not the only one: every microservice
 * validates the token again and applies its own business rules (see the course).
 * It forwards the Authorization header to the services (the default behaviour of Spring Cloud Gateway).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /**
     * The filter chain: no CSRF (token in a header, no cookie). Public: the health probe, the CORS pre-flight requests
     * (OPTIONS, sent by the browser without a token) and READING the events (the catalogue is visible to visitors,
     * like in event-service itself). Everything else needs a valid token.
     */
    @Bean
    SecurityWebFilterChain gatewayChain(ServerHttpSecurity http, CorsConfigurationSource cors) {
        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(c -> c.configurationSource(cors))
                .authorizeExchange(a -> a
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health/**").permitAll()
                        // "my events" (drafts included) needs a token: declared BEFORE the public catalogue rule
                        .pathMatchers(HttpMethod.GET, "/event-service/api/events/mine").authenticated()
                        .pathMatchers(HttpMethod.GET, "/event-service/api/events", "/event-service/api/events/**").permitAll()
                        .pathMatchers("/actuator/**").hasRole("ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(reactiveConverter())));
        return http.build();
    }

    /**
     * CORS: lets the Angular app (another origin, http://localhost:4200) call the gateway from the browser.
     * The allowed origins come from the property ticketflow.cors.allowed-origins (never "*" together with tokens).
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${ticketflow.cors.allowed-origins:http://localhost:4200}") String allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * Converts the Keycloak token into an authentication whose authorities are the realm roles (ROLE_ADMIN...).
     * The servlet converter is wrapped in an adapter because the gateway is reactive.
     */
    private ReactiveJwtAuthenticationConverterAdapter reactiveConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(realmRoles());
        return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }

    /** Reads {@code realm_access.roles} in the token and prefixes each role with ROLE_. */
    private Converter<Jwt, Collection<GrantedAuthority>> realmRoles() {
        return jwt -> {
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
                return List.of();
            }
            return roles.stream()
                    .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        };
    }
}
