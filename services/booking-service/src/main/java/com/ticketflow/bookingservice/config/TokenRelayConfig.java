package com.ticketflow.bookingservice.config;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Token relay: when booking-service calls another service (event-service, payment-service) on behalf of a user,
 * it forwards the user's JWT, so the other service knows WHO is behind the call and applies its own rules.
 */
@Configuration
public class TokenRelayConfig {

    /**
     * A Feign interceptor runs before every outgoing call. It copies the incoming token into the
     * {@code Authorization} header. If there is no JWT (for example in a test with a simulated user), it adds nothing.
     * The security context reaches this code even through the circuit breaker thread: see ResilienceConfig.
     */
    @Bean
    RequestInterceptor bearerTokenRelay() {
        return template -> {
            // PaymentClient passes the header explicitly: never add a second one (two Authorization headers = 401)
            if (template.headers().containsKey("Authorization")) {
                return;
            }
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwt) {
                template.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }
}
