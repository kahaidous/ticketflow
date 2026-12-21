package com.ticketflow.bookingservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Client of payment-service. "payment-service" is the Eureka name (load-balanced); the optional url
 * overrides it and bypasses Eureka. Its own circuit breaker is configured in config/ResilienceConfig.
 */
@FeignClient(name = "payment-service", url = "${ticketflow.clients.payment-service.url:}")
public interface PaymentClient {

    /**
     * Idempotent on the booking id: calling it twice for the same booking never charges twice.
     * {@code authorization} is the user's "Bearer ..." header, read by the CALLER in the request thread and passed as an
     * argument: the circuit breaker runs the call in another thread where the security context is not reliably available,
     * so relying on a thread-bound interceptor made payment-service answer 401. A null value means "no header".
     */
    @PostMapping("/api/payments")
    PaymentView charge(@RequestBody ChargeRequest request, @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);

    /** Idempotent: refunding an already refunded payment answers 200 with the same payment. */
    @PostMapping("/api/payments/{id}/refund")
    PaymentView refund(@PathVariable("id") Long id, @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}
