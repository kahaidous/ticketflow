package com.ticketflow.bookingservice;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ticketflow.bookingservice.clients.EventClient;
import com.ticketflow.bookingservice.clients.EventView;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Who may do what with a booking: Salma, Youssef (both CUSTOMER), Karim (ORGANIZER) and Amina (ADMIN). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:bookingsecuritytest;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class BookingSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean EventClient events;

    private static RequestPostProcessor as(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private Integer salmaBooks() throws Exception {
        when(events.get(1L)).thenReturn(new EventView(1L, "Jazz night", Instant.now().plus(30, ChronoUnit.DAYS),
                new BigDecimal("150.00"), 100, "PUBLISHED"));
        String json = mvc.perform(post("/api/bookings").with(as("salma-sub", "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"eventId\":1,\"customerId\":1,\"quantity\":2}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    @Test
    void bookingWithoutTokenIs401() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":1,\"customerId\":1,\"quantity\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anOrganizerCannotBook() throws Exception {
        mvc.perform(post("/api/bookings").with(as("karim-sub", "ORGANIZER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"eventId\":1,\"customerId\":1,\"quantity\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void theOwnerReadsHisBookingButAnotherCustomerGets403() throws Exception {
        Integer id = salmaBooks();

        mvc.perform(get("/api/bookings/{id}", id).with(as("salma-sub", "CUSTOMER"))).andExpect(status().isOk());
        mvc.perform(get("/api/bookings/{id}", id).with(as("youssef-sub", "CUSTOMER"))).andExpect(status().isForbidden());
    }

    @Test
    void youssefCannotCancelSalmasBooking() throws Exception {
        Integer id = salmaBooks();

        mvc.perform(post("/api/bookings/{id}/cancel", id).with(as("youssef-sub", "CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/bookings/{id}/cancel", id).with(as("salma-sub", "CUSTOMER")))
                .andExpect(status().isOk());
    }

    @Test
    void youssefCannotPaySalmasBooking() throws Exception {
        Integer id = salmaBooks();

        mvc.perform(post("/api/bookings/{id}/pay", id).with(as("youssef-sub", "CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdminCanReadAnyBooking() throws Exception {
        Integer id = salmaBooks();

        mvc.perform(get("/api/bookings/{id}", id).with(as("amina-sub", "ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void aCustomerOnlyListsHisOwnBookings() throws Exception {
        salmaBooks();

        mvc.perform(get("/api/bookings").with(as("youssef-sub", "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
