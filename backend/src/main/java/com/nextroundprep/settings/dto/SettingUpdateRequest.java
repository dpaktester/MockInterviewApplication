package com.nextroundprep.settings.dto;

import jakarta.validation.constraints.Size;

/** An edit to one setting. A {@code null} value clears the setting. */
public record SettingUpdateRequest(@Size(max = 20_000) String value) {}
