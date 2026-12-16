package com.ticketflow.customerservice.controllers;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The customer API is for the back office: 401 without token, 403 for a CUSTOMER, 200 for an ADMIN. */
@SpringBootTest
@AutoConfigureMockMvc
class CustomerSecurityTest {

    @Autowired MockMvc mvc;

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(j -> j.subject(role.toLowerCase() + "-sub")).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/customers")).andExpect(status().isUnauthorized());
    }

    @Test
    void aCustomerIs403() throws Exception {
        mvc.perform(get("/api/customers").with(as("CUSTOMER"))).andExpect(status().isForbidden());
    }

    @Test
    void anAdminIs200() throws Exception {
        mvc.perform(get("/api/customers").with(as("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void theDemoEndpointsStayPublic() throws Exception {
        mvc.perform(get("/api/customers/whoami")).andExpect(status().isOk());
    }
}
