package com.ticketflow.notificationservice;

import static com.ticketflow.notificationservice.TestEvents.event;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketflow.notificationservice.repos.NotificationRepo;
import com.ticketflow.notificationservice.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The REST API used by the Angular notification centre. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:apitest;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class NotificationApiTest {

    @Autowired MockMvc mockMvc;

    /** A logged-in user: the notifications are linked to the "sub" of the token. */
    private static RequestPostProcessor as(String sub) {
        return jwt().jwt(j -> j.subject(sub));
    }
    @Autowired NotificationService service;
    @Autowired NotificationRepo repo;

    @BeforeEach
    void threeNotificationsForCustomer2AndOneForCustomer3() {
        repo.deleteAll();
        service.handle(event("e-1", "PaymentSucceeded", 2L, 1L));
        service.handle(event("e-2", "PaymentFailed", 2L, 2L));
        service.handle(event("e-3", "BookingCancelled", 2L, 3L));
        service.handle(event("e-4", "PaymentSucceeded", 3L, 4L));
    }

    @Test
    void listsOnlyTheNotificationsOfTheCustomerNewestFirst() throws Exception {
        mockMvc.perform(get("/api/notifications").with(as("sub-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].type").value("BOOKING_CANCELLED"))
                .andExpect(jsonPath("$.items[0].read").value(false));
    }

    @Test
    void paginates() throws Exception {
        mockMvc.perform(get("/api/notifications").with(as("sub-2")).param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void countsUnreadThenMarksOneAsRead() throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count").with(as("sub-2")))
                .andExpect(jsonPath("$.unread").value(3));
        Long id = repo.findAll().stream().filter(n -> n.getCustomerId() == 2L).findFirst().orElseThrow().getId();

        mockMvc.perform(post("/api/notifications/" + id + "/read").with(as("sub-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/notifications/unread-count").with(as("sub-2")))
                .andExpect(jsonPath("$.unread").value(2));
        mockMvc.perform(get("/api/notifications").with(as("sub-2")).param("unreadOnly", "true"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void marksEverythingAsReadForOneCustomerOnly() throws Exception {
        mockMvc.perform(post("/api/notifications/read-all").with(as("sub-2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marked").value(3));

        mockMvc.perform(get("/api/notifications/unread-count").with(as("sub-2")))
                .andExpect(jsonPath("$.unread").value(0));
        mockMvc.perform(get("/api/notifications/unread-count").with(as("sub-3")))
                .andExpect(jsonPath("$.unread").value(1)); // the other customer is untouched
    }

    @Test
    void answers404ForAnUnknownNotificationAnd401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/notifications/999999/read").with(as("sub-2"))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void aUserCannotMarkSomebodyElsesNotificationAsRead() throws Exception {
        Long id = repo.findAll().stream().filter(n -> n.getCustomerId() == 2L).findFirst().orElseThrow().getId();

        mockMvc.perform(post("/api/notifications/" + id + "/read").with(as("sub-3")))
                .andExpect(status().isNotFound()); // 404 and not 403: he must not learn that the id exists
        mockMvc.perform(get("/api/notifications/unread-count").with(as("sub-2")))
                .andExpect(jsonPath("$.unread").value(3));
    }

    @Test
    void theStreamStaysOpenForLiveEvents() throws Exception {
        mockMvc.perform(get("/api/notifications/stream").with(as("sub-2")))
                .andExpect(request().asyncStarted());
    }
}
