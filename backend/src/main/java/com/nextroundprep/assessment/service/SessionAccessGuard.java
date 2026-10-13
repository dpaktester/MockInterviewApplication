package com.nextroundprep.assessment.service;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The single answer to "may this person look at this session?".
 *
 * <p>Results, recruiter review and feedback all need the same rule, and three
 * copies of it would eventually disagree — which, for an access check, means
 * one of them is a leak. The rule is:
 *
 * <ul>
 *   <li>an administrator sees everything;
 *   <li>a candidate sees their own sessions;
 *   <li>a recruiter sees sessions belonging to their own organisation.
 * </ul>
 *
 * <p>A session with no organisation is a candidate's private practice run and
 * stays invisible to recruiters however the ids line up.
 *
 * <p>Refusals are {@code 404}, never {@code 403}: a {@code 403} would confirm
 * that a session exists at that id, which is exactly what someone probing for
 * another candidate's work wants to learn.
 */
@Component
public class SessionAccessGuard {

    private final AssessmentSessionRepository sessions;
    private final UserRepository users;

    public SessionAccessGuard(AssessmentSessionRepository sessions, UserRepository users) {
        this.sessions = sessions;
        this.users = users;
    }

    /** Loads a session the principal is allowed to read, or throws {@code 404}. */
    @Transactional(readOnly = true)
    public AssessmentSession requireReadable(UUID sessionId, AppUserPrincipal principal) {
        AssessmentSession session =
                sessions.findDetailById(sessionId).orElseThrow(() -> NotFoundException.of("Session"));
        if (canRead(session, principal)) {
            return session;
        }
        throw NotFoundException.of("Session");
    }

    public boolean canRead(AssessmentSession session, AppUserPrincipal principal) {
        if (principal.isAdmin() || session.isOwnedBy(principal.id())) {
            return true;
        }
        return principal.hasRole(RoleCode.ROLE_RECRUITER) && sharesOrganisation(session, principal);
    }

    /** True when the session belongs to the principal's organisation. */
    public boolean sharesOrganisation(AssessmentSession session, AppUserPrincipal principal) {
        UUID sessionOrg = session.getOrganizationId();
        if (sessionOrg == null) {
            return false;
        }
        return organisationOf(principal).filter(sessionOrg::equals).isPresent();
    }

    /** The principal's organisation, if they belong to one. */
    @Transactional(readOnly = true)
    public Optional<UUID> organisationOf(AppUserPrincipal principal) {
        return users.findById(principal.id()).map(User::getOrganization).map(Organization::getId);
    }
}
