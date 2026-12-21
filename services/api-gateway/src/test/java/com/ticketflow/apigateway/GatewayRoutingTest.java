package com.ticketflow.apigateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Starts the gateway on a random port and a tiny stub HTTP server standing in for
 * customer-service, so the routing can be tested without running the real service.
 *
 * <p>Eureka is disabled: the discovery locator builds the route /customer-service/** from
 * the services known to the in-memory SimpleDiscoveryClient (declared below) instead of
 * the real Eureka server.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
        "eureka.client.enabled=false",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:9999/realms/test",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9999/realms/test/protocol/openid-connect/certs",
        "spring.cloud.config.enabled=false",
        "spring.config.import=",
        "spring.cloud.gateway.server.webflux.discovery.locator.enabled=true",
        "spring.cloud.gateway.server.webflux.discovery.locator.lower-case-service-id=true",
        "spring.cloud.gateway.server.webflux.default-filters[0]=AddResponseHeader=X-Served-By, api-gateway"
})
class GatewayRoutingTest {

    /**
     * Replaces the real token validation (which would need Keycloak): any "Bearer ..." token is accepted and
     * represents Salma, a CUSTOMER. The point of these tests is the gateway rules, not the cryptography.
     */
    @TestConfiguration
    static class FakeTokens {
        @Bean
        ReactiveJwtDecoder jwtDecoder() {
            return token -> Mono.just(Jwt.withTokenValue(token).header("alg", "none").subject("salma-sub")
                    .claim("realm_access", java.util.Map.of("roles", java.util.List.of("CUSTOMER"))).build());
        }
    }


    private static final AtomicReference<String> lastBackendPath = new AtomicReference<>();
    private static final HttpServer backend = startBackend();

    private static HttpServer startBackend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                lastBackendPath.set(exchange.getRequestURI().getPath());
                byte[] body = "{\"id\":1,\"firstName\":\"Sara\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void backendUrl(DynamicPropertyRegistry registry) {
        // Declares the stub as the one and only instance of "customer-service"
        registry.add("spring.cloud.discovery.client.simple.instances.customer-service[0].uri",
                () -> "http://127.0.0.1:" + backend.getAddress().getPort());
    }

    @AfterAll
    static void stopBackend() {
        backend.stop(0);
    }

    @Value("${local.server.port}")
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    /** A call WITH a token (the fake decoder accepts any token). */
    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Authorization", "Bearer test-token")
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** A call WITHOUT any token. */
    private HttpResponse<String> getAnonymous(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void forwardsCustomerRequestsToTheBackend() throws Exception {
        HttpResponse<String> response = get("/customer-service/api/customers/1");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Sara");
        assertThat(lastBackendPath.get()).isEqualTo("/api/customers/1");
    }

    @Test
    void addsTheGatewayResponseHeader() throws Exception {
        HttpResponse<String> response = get("/customer-service/api/customers");

        assertThat(response.headers().firstValue("X-Served-By")).contains("api-gateway");
    }

    @Test
    void servicesAreOnlyReachableThroughTheirServiceName() throws Exception {
        // The locator builds /{service-name}/** : the bare /api/customers has no route
        assertThat(get("/api/customers").statusCode()).isEqualTo(404);
    }

    @Test
    void unknownPathsAreNotRouted() throws Exception {
        assertThat(get("/api/unknown").statusCode()).isEqualTo(404);
    }

    @Test
    void aRequestWithoutTokenIsRejectedByTheGateway() throws Exception {
        lastBackendPath.set(null);

        assertThat(getAnonymous("/customer-service/api/customers/1").statusCode()).isEqualTo(401);
        assertThat(lastBackendPath.get()).isNull(); // the backend was never called
    }

    @Test
    void myEventsNeedsAToken() throws Exception {
        // "mine" lists drafts: unlike the public catalogue, an anonymous call must stop at the gateway (401, not 404)
        assertThat(getAnonymous("/event-service/api/events/mine").statusCode()).isEqualTo(401);
    }

    @Test
    void readingTheEventCatalogueIsPublicButWritingIsNot() throws Exception {
        // No "event-service" is declared in this test: a 404 (no route) proves the request passed the security
        // filter, while a 401 would mean that the gateway rejected it.
        assertThat(getAnonymous("/event-service/api/events").statusCode()).isEqualTo(404);
        HttpRequest post = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/event-service/api/events"))
                .POST(HttpRequest.BodyPublishers.ofString("{}")).header("Content-Type", "application/json").build();
        assertThat(client.send(post, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        HttpResponse<String> response = getAnonymous("/actuator/health"); // public: no token

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP");
    }
}
