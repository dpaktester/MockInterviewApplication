package com.nextroundprep.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.Role;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import com.nextroundprep.user.repository.RoleRepository;
import com.nextroundprep.user.repository.UserRepository;
import java.util.Arrays;
import java.util.LinkedHashSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base class for the fast web test suite.
 *
 * <p>Runs the whole application on in-memory H2 with Hibernate generating the
 * schema, so no Docker daemon is required. Flyway is disabled in the {@code
 * test} profile, which means the reference roles that {@code
 * V11__reference_roles.sql} inserts in a real deployment are seeded here
 * instead — see {@link #seedRoles()}.
 *
 * <p>Each test runs in a transaction that is rolled back afterwards, so tests
 * cannot see each other's rows and ordering is irrelevant.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class AbstractWebTest {

    protected static final String STRONG_PASSWORD = "CorrectHorseBatteryStaple1!";

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void seedRoles() {
        Arrays.stream(RoleCode.values())
                .filter(code -> roleRepository.findByCode(code).isEmpty())
                .forEach(code -> roleRepository.save(new Role(code, code.shortName(), null)));
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    /** Creates an active account with the given roles and {@link #STRONG_PASSWORD}. */
    protected User createUser(String email, RoleCode... roles) {
        User user = new User(email, passwordEncoder.encode(STRONG_PASSWORD), "Test " + email);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        user.setRoles(new LinkedHashSet<>(roleRepository.findByCodeIn(Arrays.asList(roles))));
        return userRepository.save(user);
    }

    /**
     * Authenticates the request as the given user.
     *
     * <p>{@code @WithMockUser} cannot be used: the controllers resolve
     * {@code @AuthenticationPrincipal AppUserPrincipal}, and Spring's mock
     * principal is a different type, so the argument would silently be null.
     */
    protected RequestPostProcessor as(User user) {
        AppUserPrincipal principal = AppUserPrincipal.from(user);
        return SecurityMockMvcRequestPostProcessors.authentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
}
