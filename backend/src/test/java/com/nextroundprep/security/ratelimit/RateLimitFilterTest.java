package com.nextroundprep.security.ratelimit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.security.dto.LoginRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the limiter is actually wired into the request path.
 *
 * <p>The rest of the suite runs with {@code nrp.rate-limit.enabled=false} so
 * functional tests are not throttled; this class turns it back on with a tiny
 * allowance, which is why it declares its own context.
 */
@SpringBootTest(
        properties = {
            "nrp.rate-limit.enabled=true",
            "nrp.rate-limit.auth-requests-per-minute=3",
            "nrp.rate-limit.api-requests-per-minute=5"
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Rate limit filter")
class RateLimitFilterTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RateLimiter limiter;

    @BeforeEach
    void clearCounters() {
        limiter.reset();
    }

    private void login() throws Exception {
        mockMvc.perform(
                post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                objectMapper.writeValueAsString(
                                        new LoginRequest("nobody@example.com", "WrongPassword1!"))));
    }

    @Test
    @DisplayName("refuses a burst of sign-in attempts with 429 and a Retry-After header")
    void throttlesRepeatedLoginAttempts() throws Exception {
        for (int i = 0; i < 3; i++) {
            login();
        }

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(
                                                new LoginRequest(
                                                        "nobody@example.com", "WrongPassword1!"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.error").value("RATE_LIMITED"));
    }

    @Test
    @DisplayName("counts authentication separately from the rest of the API")
    void otherApiTrafficKeepsItsOwnAllowance() throws Exception {
        for (int i = 0; i < 4; i++) {
            login();
        }

        // The auth bucket is exhausted; an unrelated API call is still served
        // (401 here, because it is unauthenticated - but not 429).
        mockMvc.perform(get("/api/v1/catalog/skills"))
                .andExpect(status().is(not429()));
    }

    private static org.hamcrest.Matcher<Integer> not429() {
        return org.hamcrest.Matchers.not(429);
    }
}
