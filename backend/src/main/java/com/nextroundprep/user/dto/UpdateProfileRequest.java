package com.nextroundprep.user.dto;

import jakarta.validation.constraints.Size;

/** Self-service update of the fields a user owns on their own account. */
public record UpdateProfileRequest(@Size(min = 2, max = 150) String fullName) {}
