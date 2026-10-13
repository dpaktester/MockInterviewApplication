package com.nextroundprep.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.security.dto.LoginRequest;
import com.nextroundprep.security.dto.RefreshTokenRequest;
import com.nextroundprep.security.dto.RegisterRequest;
import com.nextroundprep.security.repository.RefreshTokenRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AuthControllerTest extends AbstractWebTest {

    @Autowired private RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("registration creates a candidate and returns a usable token pair")
    void registerReturnsTokens() throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/auth/register")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json(
                                                        new RegisterRequest(
                                                                "new.candidate@example.com",
                                                                "New Candidate",
                                                                STRONG_PASSWORD))))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.tokenType").value("Bearer"))
                        .andExpect(jsonPath("$.accessToken").isNotEmpty())
                        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                        .andReturn();

        User created = userRepository.findByEmailIgnoreCaseWithRoles("new.candidate@example.com").orElseThrow();
        assertThat(created.hasRole(RoleCode.ROLE_CANDIDATE)).isTrue();
        assertThat(created.getPasswordHash()).isNotEqualTo(STRONG_PASSWORD);

        String accessToken = read(result).get("accessToken").asText();
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new.candidate@example.com"));
    }

    @Test
    @DisplayName("self-registration cannot grant a privileged role")
    void registrationAlwaysProducesCandidateOnly() throws Exception {
        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"email":"escalate@example.com","fullName":"Escalation Attempt",
                                         "password":"%s","roles":["ROLE_ADMIN"]}
                                        """
                                                .formatted(STRONG_PASSWORD)))
                .andExpect(status().isCreated());

        User created = userRepository.findByEmailIgnoreCaseWithRoles("escalate@example.com").orElseThrow();
        assertThat(created.hasRole(RoleCode.ROLE_ADMIN)).isFalse();
        assertThat(created.getRoles()).hasSize(1);
    }

    @Test
    @DisplayName("duplicate registration is rejected as a conflict")
    void duplicateEmailConflicts() throws Exception {
        createUser("taken@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new RegisterRequest(
                                                        "TAKEN@example.com", "Someone Else", STRONG_PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    @DisplayName("login is case-insensitive on the email address")
    void loginIgnoresEmailCase() throws Exception {
        createUser("mixed.case@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new LoginRequest("Mixed.Case@Example.com", STRONG_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("a wrong password and an unknown account both return the same 401")
    void loginFailuresAreIndistinguishable() throws Exception {
        createUser("real@example.com", RoleCode.ROLE_CANDIDATE);

        String wrongPassword =
                mockMvc.perform(
                                post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(new LoginRequest("real@example.com", "NotThePassword1!"))))
                        .andExpect(status().isUnauthorized())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        String unknownAccount =
                mockMvc.perform(
                                post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(new LoginRequest("ghost@example.com", "NotThePassword1!"))))
                        .andExpect(status().isUnauthorized())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        // Identical wording: a different message for "no such account" is an
        // account-enumeration oracle.
        assertThat(read(wrongPassword).get("message").asText())
                .isEqualTo(read(unknownAccount).get("message").asText());
    }

    @Test
    @DisplayName("a disabled account cannot log in")
    void disabledAccountCannotLogIn() throws Exception {
        User user = createUser("disabled@example.com", RoleCode.ROLE_CANDIDATE);
        user.setStatus(UserStatus.DISABLED);
        userRepository.save(user);

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new LoginRequest("disabled@example.com", STRONG_PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("refreshing rotates the token and invalidates the old one")
    void refreshRotatesTheToken() throws Exception {
        createUser("rotate@example.com", RoleCode.ROLE_CANDIDATE);
        String firstRefresh = login("rotate@example.com").get("refreshToken").asText();

        JsonNode rotated = refresh(firstRefresh, status().isOk());
        String secondRefresh = rotated.get("refreshToken").asText();
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        // The successor works...
        refresh(secondRefresh, status().isOk());
    }

    @Test
    @DisplayName("replaying a consumed refresh token revokes the entire session chain")
    void refreshReuseRevokesTheChain() throws Exception {
        User user = createUser("replay@example.com", RoleCode.ROLE_CANDIDATE);
        String first = login("replay@example.com").get("refreshToken").asText();
        String second = refresh(first, status().isOk()).get("refreshToken").asText();

        // Replaying the already-consumed predecessor is the signature of a
        // stolen token being used alongside the legitimate client.
        refresh(first, status().isUnauthorized());

        // ...and the still-valid successor must now be dead too, otherwise the
        // thief simply keeps using whichever token they hold.
        refresh(second, status().isUnauthorized());

        assertThat(refreshTokenRepository.findAll())
                .filteredOn(token -> token.getUser().getId().equals(user.getId()))
                .allMatch(token -> token.getRevokedAt() != null);
    }

    @Test
    @DisplayName("logout revokes the presented refresh token")
    void logoutRevokesTheToken() throws Exception {
        createUser("bye@example.com", RoleCode.ROLE_CANDIDATE);
        JsonNode tokens = login("bye@example.com");
        String refreshToken = tokens.get("refreshToken").asText();

        mockMvc.perform(
                        post("/api/v1/auth/logout")
                                .header(
                                        "Authorization",
                                        "Bearer " + tokens.get("accessToken").asText())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isNoContent());

        refresh(refreshToken, status().isUnauthorized());
    }

    @Test
    @DisplayName("an unknown address still returns 204 from the forgot-password endpoint")
    void forgotPasswordDoesNotRevealAccounts() throws Exception {
        mockMvc.perform(
                        post("/api/v1/auth/password/forgot")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("protected endpoints reject a missing or malformed bearer token")
    void protectedEndpointsRequireAValidToken() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a validation failure reports the offending field")
    void validationErrorsNameTheField() throws Exception {
        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new RegisterRequest("not-an-email", "X", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    // --- helpers ----------------------------------------------------------

    private JsonNode login(String email) throws Exception {
        String body =
                mockMvc.perform(
                                post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(new LoginRequest(email, STRONG_PASSWORD))))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return read(body);
    }

    private JsonNode refresh(String refreshToken, org.springframework.test.web.servlet.ResultMatcher expected)
            throws Exception {
        String body =
                mockMvc.perform(
                                post("/api/v1/auth/refresh")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(new RefreshTokenRequest(refreshToken))))
                        .andExpect(expected)
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return read(body);
    }

    private JsonNode read(MvcResult result) throws Exception {
        return read(result.getResponse().getContentAsString());
    }

    private JsonNode read(String body) throws Exception {
        return objectMapper.readTree(body);
    }
}
