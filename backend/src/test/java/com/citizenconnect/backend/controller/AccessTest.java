package com.citizenconnect.backend.controller;

import com.citizenconnect.backend.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.admin.email=admin@example.com", "app.admin.password=admin-password"})
class AccessTest {

    private static final Map<String, Object> ISSUE = Map.of("title", "Water leak", "description", "Three days",
            "category", "Water", "location", "Sector 8");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;

    @Test
    void passwordsAreHashed() throws Exception {
        JsonNode user = register();
        assertTrue(users.findById(user.get("id").asLong()).orElseThrow().getPassword().startsWith("$2"));
    }

    @Test
    void nothingWorksWithoutSigningIn() throws Exception {
        mvc.perform(get("/api/issues")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").param("requesterEmail", "admin@example.com")).andExpect(status().isUnauthorized());
        mvc.perform(body(post("/api/issues"), ISSUE)).andExpect(status().isUnauthorized());
        mvc.perform(get("/h2-console")).andExpect(status().isUnauthorized());
    }

    @Test
    void citizensOnlyReportAndReadTheirOwn() throws Exception {
        JsonNode citizen = register();
        mvc.perform(as(citizen, body(post("/api/issues"), ISSUE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reporter.name").value("Test User"))
                .andExpect(jsonPath("$.reporter.phoneNumber").doesNotExist());
        mvc.perform(as(citizen, get("/api/issues/mine"))).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(as(register(), get("/api/issues/mine"))).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(citizen, get("/api/issues"))).andExpect(status().isForbidden());
        mvc.perform(as(citizen, get("/api/admin/users"))).andExpect(status().isForbidden());
    }

    @Test
    void adminEmailCannotBeRegistered() throws Exception {
        mvc.perform(body(post("/api/auth/register"),
                        Map.of("name", "Someone", "email", "admin@example.com", "password", "password123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void newRoleAndSuspensionApplyAtOnce() throws Exception {
        JsonNode admin = send(post("/api/auth/login"), Map.of("email", "admin@example.com", "password", "admin-password"));
        JsonNode user = register();
        String account = "/api/admin/users/" + user.get("id").asLong();

        mvc.perform(as(admin, body(patch(account + "/role"), Map.of("role", "politician"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("POLITICIAN"));
        mvc.perform(as(user, get("/api/issues"))).andExpect(status().isOk());

        mvc.perform(as(admin, body(patch(account + "/status"), Map.of("status", "suspended")))).andExpect(status().isOk());
        mvc.perform(as(user, get("/api/issues"))).andExpect(status().isUnauthorized());
    }

    @Test
    void onboardingChangesTheSignedInAccount() throws Exception {
        JsonNode user = register();
        mvc.perform(as(user, body(post("/api/auth/onboarding"), Map.of("name", "New Name", "phoneNumber", "9876543210"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(user.get("email").asText()))
                .andExpect(jsonPath("$.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void browsersMaySendTheTokenFromTheWebsite() throws Exception {
        mvc.perform(options("/api/issues").header("Origin", "http://localhost:30702")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:30702"));
    }

    private JsonNode register() throws Exception {
        return send(post("/api/auth/register"),
                Map.of("name", "Test User", "email", UUID.randomUUID() + "@example.com", "password", "password123"));
    }

    private JsonNode send(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        var response = mvc.perform(body(request, body)).andReturn().getResponse();
        assertEquals(200, response.getStatus(), response.getContentAsString());
        return json.readTree(response.getContentAsString());
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    private static MockHttpServletRequestBuilder as(JsonNode user, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + user.get("token").asText());
    }
}
