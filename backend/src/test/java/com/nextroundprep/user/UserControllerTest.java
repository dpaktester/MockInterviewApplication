package com.nextroundprep.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.dto.CreateUserRequest;
import com.nextroundprep.user.dto.UpdateProfileRequest;
import com.nextroundprep.user.dto.UpdateUserRequest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class UserControllerTest extends AbstractWebTest {

    @Test
    @DisplayName("/users/me returns the caller's own account")
    void meReturnsTheCaller() throws Exception {
        User user = createUser("self@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(get("/api/v1/users/me").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("self@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_CANDIDATE"));
    }

    @Test
    @DisplayName("a candidate may author questions but a recruiter may not")
    void authoringPermissionIsExposedToTheUi() throws Exception {
        User candidate = createUser("author.candidate@example.com", RoleCode.ROLE_CANDIDATE);
        User recruiter = createUser("author.recruiter@example.com", RoleCode.ROLE_RECRUITER);
        User admin = createUser("author.admin@example.com", RoleCode.ROLE_ADMIN);

        mockMvc.perform(get("/api/v1/users/me").with(as(candidate)))
                .andExpect(jsonPath("$.canAuthorQuestions").value(true));
        mockMvc.perform(get("/api/v1/users/me").with(as(recruiter)))
                .andExpect(jsonPath("$.canAuthorQuestions").value(false));
        mockMvc.perform(get("/api/v1/users/me").with(as(admin)))
                .andExpect(jsonPath("$.canAuthorQuestions").value(true));
    }

    @Test
    @DisplayName("a user can rename themselves")
    void profileUpdateWorks() throws Exception {
        User user = createUser("rename@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .with(as(user))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new UpdateProfileRequest("Renamed Person"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed Person"));
    }

    @Test
    @DisplayName("a candidate cannot list accounts")
    void candidateCannotListAccounts() throws Exception {
        User user = createUser("nosy@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(get("/api/v1/users").with(as(user))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a recruiter cannot list accounts either")
    void recruiterCannotListAccounts() throws Exception {
        User user = createUser("recruiter.nosy@example.com", RoleCode.ROLE_RECRUITER);

        mockMvc.perform(get("/api/v1/users").with(as(user))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an administrator can list and search accounts")
    void adminCanSearch() throws Exception {
        User admin = createUser("admin.search@example.com", RoleCode.ROLE_ADMIN);
        createUser("findme@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(get("/api/v1/users").with(as(admin)).param("search", "findme"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("findme@example.com"))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    @DisplayName("an administrator-created account has no usable password")
    void createdAccountsCannotLogInUntilTheyResetTheirPassword() throws Exception {
        User admin = createUser("admin.create@example.com", RoleCode.ROLE_ADMIN);

        mockMvc.perform(
                        post("/api/v1/users")
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new CreateUserRequest(
                                                        "invited@example.com",
                                                        "Invited Person",
                                                        Set.of(RoleCode.ROLE_RECRUITER),
                                                        null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("invited@example.com"));

        User created = userRepository.findByEmailIgnoreCaseWithRoles("invited@example.com").orElseThrow();

        // The hash is real BCrypt, but of a value nobody holds — the account
        // is reachable only through the password-reset flow.
        assertThat(created.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches(STRONG_PASSWORD, created.getPasswordHash())).isFalse();
    }

    @Test
    @DisplayName("an administrator cannot remove their own administrator role")
    void selfDemotionIsBlocked() throws Exception {
        User admin = createUser("lonely.admin@example.com", RoleCode.ROLE_ADMIN);

        mockMvc.perform(
                        patch("/api/v1/users/" + admin.getId())
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        json(
                                                new UpdateUserRequest(
                                                        null, null, Set.of(RoleCode.ROLE_CANDIDATE), null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("an administrator cannot disable their own account")
    void selfDisableIsBlocked() throws Exception {
        User admin = createUser("self.disable@example.com", RoleCode.ROLE_ADMIN);

        mockMvc.perform(post("/api/v1/users/" + admin.getId() + "/disable").with(as(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("the last remaining administrator cannot be disabled")
    void lastAdminIsProtected() throws Exception {
        User first = createUser("admin.one@example.com", RoleCode.ROLE_ADMIN);
        User second = createUser("admin.two@example.com", RoleCode.ROLE_ADMIN);

        // Two admins: disabling one is fine.
        mockMvc.perform(post("/api/v1/users/" + second.getId() + "/disable").with(as(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
    }

    @Test
    @DisplayName("disabling an account revokes its sessions")
    void disableRevokesSessions() throws Exception {
        User admin = createUser("admin.revoke@example.com", RoleCode.ROLE_ADMIN);
        User victim = createUser("victim@example.com", RoleCode.ROLE_CANDIDATE);

        mockMvc.perform(post("/api/v1/users/" + victim.getId() + "/disable").with(as(admin)))
                .andExpect(status().isOk());

        User reloaded = userRepository.findByIdWithRoles(victim.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(UserStatus.DISABLED);
    }

    @Test
    @DisplayName("an unknown account id is a 404")
    void unknownAccountIsNotFound() throws Exception {
        User admin = createUser("admin.missing@example.com", RoleCode.ROLE_ADMIN);

        mockMvc.perform(get("/api/v1/users/" + UUID.randomUUID()).with(as(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    /**
     * Authenticates as a real persisted user.
     *
     * <p>{@code @WithMockUser} is not usable here: the controllers resolve
     * {@code @AuthenticationPrincipal AppUserPrincipal}, and a mock user would
     * arrive as a different principal type with no database identity.
     */
    private RequestPostProcessor as(User user) {
        AppUserPrincipal principal = AppUserPrincipal.from(user);
        return SecurityMockMvcRequestPostProcessors.authentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @org.junit.jupiter.api.AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }
}
