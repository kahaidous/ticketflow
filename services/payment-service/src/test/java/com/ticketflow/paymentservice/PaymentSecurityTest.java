package com.ticketflow.paymentservice;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Who may call payment-service: nobody without a token, CUSTOMER and ADMIN to pay, only ADMIN to list. */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentSecurityTest {

    private static final String CHARGE = "{\"bookingId\":9001,\"amount\":150.00,\"cardToken\":\"tok_ok\"}";

    @Autowired MockMvc mvc;

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(j -> j.subject(role.toLowerCase() + "-sub")).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void withoutTokenEverythingIs401() throws Exception {
        mvc.perform(post("/api/payments").contentType(MediaType.APPLICATION_JSON).content(CHARGE))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payments/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void aCustomerCanPay() throws Exception {
        mvc.perform(post("/api/payments").with(as("CUSTOMER")).contentType(MediaType.APPLICATION_JSON).content(CHARGE))
                .andExpect(status().isCreated());
    }

    @Test
    void anOrganizerCannotPay() throws Exception {
        mvc.perform(post("/api/payments").with(as("ORGANIZER")).contentType(MediaType.APPLICATION_JSON).content(CHARGE))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAnAdminCanListAllPayments() throws Exception {
        mvc.perform(get("/api/payments").with(as("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/payments").with(as("ADMIN"))).andExpect(status().isOk());
    }
}
