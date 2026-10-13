package com.nextroundprep.user.controller;

import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.dto.CreateUserRequest;
import com.nextroundprep.user.dto.CurrentUserResponse;
import com.nextroundprep.user.dto.UpdateProfileRequest;
import com.nextroundprep.user.dto.UpdateUserRequest;
import com.nextroundprep.user.dto.UserResponse;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.UserStatus;
import com.nextroundprep.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Self-service profile endpoints plus administrator account management. */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Current-user profile and administrator account management")
public class UserController {

    /**
     * Sort allow-list. Only columns that are safe to order by: sorting on a
     * secret column is a way to read it one comparison at a time.
     */
    private static final Set<String> SORTABLE =
            Set.of("createdAt", "email", "fullName", "status", "lastLoginAt");

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(
            summary = "The authenticated user",
            description = "Includes derived permission flags so the UI does not reimplement the role rules.")
    public CurrentUserResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
        return userService.currentUser(principal);
    }

    @PatchMapping("/me")
    @Operation(summary = "Update your own profile")
    public CurrentUserResponse updateMe(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateOwnProfile(principal, request);
    }

    @GetMapping
    @Operation(summary = "Search accounts", description = "Administrators only.")
    public PageResponse<UserResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) RoleCode role,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String[] sort) {
        return userService.search(
                search, status, role, PageableFactory.of(page, size, sort, SORTABLE, DEFAULT_SORT));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one account", description = "Administrators only.")
    public UserResponse get(@PathVariable UUID id) {
        return userService.get(id);
    }

    @PostMapping
    @Operation(
            summary = "Create an account",
            description =
                    "Administrators only. The account is created without a usable password; "
                            + "the new user sets one through the reset flow.")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(request));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update an account", description = "Administrators only.")
    public UserResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return userService.update(id, request, principal);
    }

    @PostMapping("/{id}/disable")
    @Operation(
            summary = "Disable an account",
            description =
                    "Administrators only. Accounts are disabled rather than deleted so that "
                            + "assessment history and audit entries stay intact.")
    public UserResponse disable(
            @PathVariable UUID id, @AuthenticationPrincipal AppUserPrincipal principal) {
        return userService.disable(id, principal);
    }
}
