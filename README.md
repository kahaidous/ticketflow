# TicketFlow

**A hands-on reference project for learning Spring Cloud and microservices, built around a real-world ticket booking platform.**

TicketFlow is an open-source educational project that takes you from
"what is a microservice?" to building resilient, event-driven, observable
distributed systems with the Spring ecosystem.

Instead of yet another e-commerce demo, it tackles problems that naturally
require distributed-systems patterns: limited seat inventory, concurrent
bookings, unreliable payment providers, and asynchronous notifications.

Le cahier des charges détaillé (en français) est disponible dans
[`docs/CAHIER_DES_CHARGES.md`](docs/CAHIER_DES_CHARGES.md). Il distingue les
composants déjà présents des éléments planifiés et des choix restant à valider.

## What you will learn

- **Service discovery & routing**: Eureka and Spring Cloud Gateway
- **Centralized configuration**: Spring Cloud Config with dynamic refresh
- **Inter-service communication**: declarative REST clients with OpenFeign
- **Resilience**: circuit breaker, retry, timeout, bulkhead and fallbacks (Resilience4J)
- **Event-driven architecture**: asynchronous messaging with Apache Kafka
- **Distributed transactions**: Saga pattern, Outbox pattern, idempotency
- **Security**: OAuth2 / OpenID Connect with Keycloak, JWT validation on every service, roles and ownership checks, token relay
- **Containerization**: Docker and Docker Compose
- **AI integration** *(later)*: natural-language search and RAG assistant with Spring AI

## Architecture

| Module | Role | Key technology                                         | Status |
|---|---|--------------------------------------------------------|---|
| `customer-service` | Customer profiles (CRUD), back-office only (ADMIN) | Spring Web, JPA, Spring Security | Done |
| `api-gateway` | Single entry point, routing, first line of defence (JWT validation), CORS for the web client | Spring Cloud Gateway, Spring Security (WebFlux) | Done |
| `discovery-server` | Service registry | Eureka                                                 | Done |
| `event-service` | Events catalog (create, publish, close); public read, ORGANIZER/ADMIN write, an organizer only manages his own events | Spring Web, JPA, Spring Security | Done |
| `config-server` | Centralized configuration | Spring Cloud Config                                    | Done |
| `booking-service` | Booking, seat counting, payment orchestration; calls `event-service` and `payment-service` (forwarding the user's token); a customer only sees and changes his own bookings | Spring Web, JPA, OpenFeign, Resilience4J, Kafka producer, Spring Security | Done |
| `payment-service` | Simulated payment provider (outcome driven by the card token), idempotent charge and refund; authenticated callers only | Spring Web, JPA, Spring Security | Done |
| `notification-service` | In-app notifications (list, unread count, live stream) built from booking events; each user only reads his own | Kafka consumer, Spring Web, JPA, SSE, Spring Security | Done |
| `keycloak` | Identity provider: login, tokens, roles `ADMIN` / `ORGANIZER` / `CUSTOMER` (realm `ticketflow`, imported from `infra/keycloak/`) | Keycloak 26, OAuth2 / OIDC | Done |
| `web-frontend` | Public event catalog with search, booking and payment (customer), event management with draft/publish (organizer), live notification bell; login through Keycloak (Authorization Code + PKCE) | Angular 22 (standalone, signals), angular-auth-oidc-client | Done (authentication, catalog, booking, organizer space) |
| `ai-assistant-service` | Read-only assistant via Telegram | Cloud AI provider + Telegram Bot API (to be confirmed) | Planned |

## Roadmap

Each step is developed on a `feature/step-XX-...` branch and frozen with a `step-XX-...` tag once merged. The numbering follows the cahier des charges; only steps already tagged are available. ✅ marks the steps that are done.

| Step | Content |
|---|---|
| ✅ `step-00-setup` | Parent POM, repo structure, CI |
| ✅ `step-01-customer-service` | First business service |
| ✅ `step-02-gateway-static` | Gateway with static routes |
| ✅ `step-03-discovery` | Eureka + load-balanced routing |
| ✅ `step-04-event-service` | Second business service |
| ✅ `step-05-config` | Config Server |
| ✅ `step-06-booking-feign` | booking-service + OpenFeign (synchronous call to event-service) |
| ✅ `step-07-persistence` | PostgreSQL for event-service and booking-service (Docker volume, Testcontainers) |
| ✅ `step-08-resilience` | Resilience4J: circuit breaker on the booking -> event call |
| ✅ `step-09-payment` | Simulated payment service, booking pays through it |
| ✅ `step-10-notification-kafka` | notification-service + first Kafka flow (payment/booking events, idempotent consumer) |
| `step-11-api-contract` | `/api/v1`, OpenAPI, explicit gateway routes |
| ✅ `step-12-security` | Keycloak, JWT validation on the gateway and every service, roles, ownership by token `sub`, token relay |
| ✅ `step-12b-angular-auth` | Angular front-end with Keycloak login (PKCE), `GET /api/events/mine` for organizer drafts, token forwarding fix for payments |
| `step-13-catalog` | Catalog features (search, pagination), Flyway migrations |
| `step-14-customer-profile` | Customer profile bound to the identity |
| `step-15-saga` | Saga, idempotency, outbox, DLT |
| `step-16-ticket` | Ticket issuing |
| `step-17-observability` | Tracing and metrics |
| `step-18-mcp-tools` | MCP tool server |
| `step-19-assistant` | AI assistant |
| `step-20-telegram-link` | Telegram account linking |
| `step-21-reports` | Reports |
| `step-22-web-catalog` | Angular catalog |
| `step-23-web-client` | Angular customer journey |
| `step-24-web-admin` | Angular back-office |
| `step-25-docs-demo` | Documentation and demo |

To follow a lesson, check out its tag: `git checkout step-01-customer-service`.
Start order with Docker Compose is handled for you: postgres and config-server, discovery-server, then the services.
event-service, booking-service and payment-service (and customer-service) store their data in PostgreSQL (one database each, volume `postgres-data`).

## Security

Every request goes through the gateway, which rejects calls without a valid token. **Each microservice validates the token again** and applies its own rules: the gateway is the first line of defence, not the only one.

    Client ──(1) login──▶ Keycloak ──(2) signed JWT──▶ Client
    Client ──(3) Authorization: Bearer <JWT>──▶ api-gateway ──▶ microservice
                                                  │               │
                                                  └─ validates the JWT (signature, expiry, issuer)
                                                                  └─ checks the role and the owner (token "sub")

| Role | Can |
|---|---|
| anonymous | read the events catalogue |
| `CUSTOMER` | book, pay and cancel **his own** bookings, read his own notifications |
| `ORGANIZER` | create, update and publish **his own** events (`GET /api/events/mine` lists them, drafts included; the date must be in the future) |
| `ADMIN` | everything, including the customer API and the actuator endpoints |

- Tokens live 5 minutes; a web client renews them with the refresh token. The Angular app sends the token only to the gateway and holds no secret.
- Ownership is based on the Keycloak `sub` claim, never on an id sent by the client.
- booking-service forwards the user's token to payment-service (passed explicitly as a header argument, because the circuit breaker runs the call in another thread) and to event-service (public reads need none). Known limit: a production system would use a service account (`client_credentials`) for service-to-service calls.
- Keycloak admin console: http://localhost:8180 (administrator set by `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD` in `infra/.env`). The realm, roles and the four **development-only** test users (salma, youssef, karim, amina) are imported from `infra/keycloak/ticketflow-realm.json`. Never reuse these accounts or passwords outside a local environment.

## Tech stack

Java 21 · Spring Boot 4 · Spring Cloud 2025.1 · Spring Security (OAuth2 resource server) · Keycloak · Resilience4J · Apache Kafka ·
PostgreSQL · Docker / Docker Compose · Angular 22 · Spring AI (later)

## Repository structure

    ticketflow/
    ├── docs/            # lessons, ADRs, templates
    ├── infra/           # docker-compose, Keycloak realm (infra/keycloak) and database init scripts
    ├── config-repo/     # local copy of the configuration (the Config Server reads a Git repository, see below)
    ├── services/        # one folder per microservice, each with its own README
    └── web-frontend/    # Angular application (see its README)

Every module is independently runnable and testable, and documents itself in
its own `README.md`.

## Getting started

Prerequisites: JDK 21, Maven (or the included wrapper), Docker.

    git clone https://github.com/<your-user>/ticketflow.git
    cd ticketflow
    mvn clean verify

Run the whole stack with Docker Compose:

    cd infra
    # infra/.env (never committed) must define CONFIG_GIT_URI, the Git repository read by the Config Server,
    # for example CONFIG_GIT_URI=https://github.com/<your-user>/ticketflow-config.git
    docker compose up -d --build

| URL | What |
|---|---|
| http://localhost:4200 | Angular web application (`cd web-frontend && npm install && npm start`) |
| http://localhost:8080 | API gateway (entry point: `/<service-name>/api/...`) |
| http://localhost:8180 | Keycloak |
| http://localhost:8761 | Eureka dashboard |
| http://localhost:8888 | Config Server |

Get a token for a development user and call the API:

    TOKEN=$(curl -s -X POST http://localhost:8180/realms/ticketflow/protocol/openid-connect/token \
      -d grant_type=password -d client_id=ticketflow-cli -d username=salma -d password=salma \
      | python3 -c "import sys,json;print(json.load(sys.stdin)['access_token'])")
    curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/booking-service/api/bookings

The `ticketflow-cli` client (password grant) exists for local tests only; web applications use the Authorization Code flow with PKCE (client `web-frontend`).

Web application: open http://localhost:4200 and log in with a development user: `salma` (CUSTOMER) books and pays, `karim` (ORGANIZER) creates then publishes events, `amina` (ADMIN) manages everything. Payment test cards: `tok_success`, `tok_declined`, `tok_insufficient_funds`.

## Who is this for?

Java developers who know Spring Boot basics and want to move into
microservices, and anyone preparing for backend or architecture interviews.

<!--
## Contributing

Contributions, issues and exercises are welcome. A `CONTRIBUTING.md` will be
added soon.
-->

## License

To be defined (MIT recommended for an educational project).

## Author

**AHAIDOUS Khadija**   | [GitHub](https://github.com/kahaidous) · [LinkedIn](https://www.linkedin.com/in/khadijaahaidous)
