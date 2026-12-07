package com.nextroundprep.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.nextroundprep.user.entity.RoleCode;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Pins the specification's authoring rule: <em>"Except interviewer anybody can
 * add questions."</em>
 *
 * <p>This rule is the single most easily broken requirement in the system — it
 * is a negative permission on one role, so any future "let recruiters help
 * fill the bank" change would silently violate it. These assertions fail
 * loudly if that happens.
 */
class RoleCodeTest {

    @Test
    @DisplayName("candidates and administrators may author questions")
    void authorsAreCandidatesAndAdmins() {
        assertThat(RoleCode.ROLE_CANDIDATE.canAuthorQuestions()).isTrue();
        assertThat(RoleCode.ROLE_ADMIN.canAuthorQuestions()).isTrue();
    }

    @Test
    @DisplayName("the recruiter/interviewer role may NOT author questions")
    void recruitersMayNotAuthor() {
        assertThat(RoleCode.ROLE_RECRUITER.canAuthorQuestions()).isFalse();
    }

    @Test
    @DisplayName("only administrators may publish a question without review")
    void onlyAdminsPublishDirectly() {
        assertThat(
                        Arrays.stream(RoleCode.values())
                                .filter(RoleCode::canPublishQuestionsDirectly)
                                .toList())
                .containsExactly(RoleCode.ROLE_ADMIN);
    }

    @ParameterizedTest
    @EnumSource(RoleCode.class)
    @DisplayName("every role code keeps the ROLE_ prefix its authority string depends on")
    void codesKeepTheRolePrefix(RoleCode code) {
        assertThat(code.name()).startsWith("ROLE_");
        assertThat(code.shortName()).doesNotStartWith("ROLE_");
        assertThat(RoleCode.fromCode(code.name())).contains(code);
    }

    @Test
    @DisplayName("an unrecognised code resolves to empty rather than throwing")
    void unknownCodeIsEmpty() {
        assertThat(RoleCode.fromCode("ROLE_SUPERUSER")).isEmpty();
    }
}
