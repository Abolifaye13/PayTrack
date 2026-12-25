package com.example.paytrack.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CsrfProtectionTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String USER = "adminA@paytrack.com";

    private static final String ENDPOINT = "/api/organisations/invoice-prefix";

    @Test
    void requestWithoutCsrfTokenIsRejected()
            throws Exception {

        mockMvc.perform(
                put(ENDPOINT)
                        .with(user(USER).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prefix":"SALES"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void requestWithInvalidCsrfTokenIsRejected()
            throws Exception {

        mockMvc.perform(
                put(ENDPOINT)
                        .with(csrf().useInvalidToken())
                        .with(user(USER).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prefix":"SALES"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void requestWithValidCsrfTokenReachesController()
            throws Exception {

        mockMvc.perform(
                put(ENDPOINT)
                        .with(csrf())
                        .with(user(USER).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prefix":"INVALID@PREFIX"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRequestDoesNotRequireCsrfToken()
            throws Exception {

        mockMvc.perform(
                get(ENDPOINT)
                        .with(user(USER).roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedUserCanObtainCsrfToken()
            throws Exception {

        mockMvc.perform(
                get("/api/csrf")
                        .with(user(USER).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").isNotEmpty())
                .andExpect(jsonPath("$.parameterName").isNotEmpty());
    }
}