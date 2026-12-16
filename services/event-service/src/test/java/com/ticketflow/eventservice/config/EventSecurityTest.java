package com.ticketflow.eventservice.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

/** Who may call what: 200 / 401 / 403 / 201 with Salma, Karim and Amina. No Keycloak needed (the JWT is simulated). */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class EventSecurityTest {

    @Autowired
    MockMvc mvc;

    private static String body() {
        return """
                {"title":"concert-%s","description":"Live","venue":"Casablanca","startsAt":"%s","price":150.00,"capacity":100}
                """.formatted(UUID.randomUUID(), Instant.now().plus(30, ChronoUnit.DAYS));
    }

    @Test
    void catalogIsPublic() throws Exception {
        mvc.perform(get("/api/events")).andExpect(status().isOk());
    }

    @Test
    void createWithoutTokenIs401() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createAsCustomerIs403() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(body())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createAsOrganizerIs201() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(body())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isCreated());
    }

    @Test
    void createAsAdminIs201() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(body())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated());
    }

    @Test
    void actuatorRefreshIsForbiddenForOrganizer() throws Exception {
        mvc.perform(post("/actuator/refresh").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isForbidden());
    }

    // ---- ownership: an organizer manages only HIS events ----

    private String createAs(String sub, String role) throws Exception {
        String location = mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(body())
                        .with(jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority(role))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return location.substring(location.lastIndexOf('/') + 1);
    }

    @Test
    void organizerCanPublishHisOwnEvent() throws Exception {
        String id = createAs("karim-sub", "ROLE_ORGANIZER");

        mvc.perform(post("/api/events/" + id + "/publish")
                        .with(jwt().jwt(j -> j.subject("karim-sub")).authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk());
    }

    @Test
    void organizerCannotPublishSomeoneElsesEvent() throws Exception {
        String id = createAs("karim-sub", "ROLE_ORGANIZER");

        mvc.perform(post("/api/events/" + id + "/publish")
                        .with(jwt().jwt(j -> j.subject("other-sub")).authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanPublishAnyEvent() throws Exception {
        String id = createAs("karim-sub", "ROLE_ORGANIZER");

        mvc.perform(post("/api/events/" + id + "/publish")
                        .with(jwt().jwt(j -> j.subject("amina-sub")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }
}
