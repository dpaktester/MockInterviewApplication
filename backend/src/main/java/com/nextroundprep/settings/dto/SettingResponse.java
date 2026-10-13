package com.nextroundprep.settings.dto;

import com.nextroundprep.settings.entity.ApplicationSetting;
import java.time.Instant;
import java.util.UUID;

public record SettingResponse(
        UUID id,
        String key,
        String value,
        String valueType,
        String category,
        String description,
        boolean editable,
        Instant updatedAt) {

    public static SettingResponse from(ApplicationSetting setting) {
        return new SettingResponse(
                setting.getId(),
                setting.getKey(),
                setting.getValue(),
                setting.getValueType().name(),
                setting.getCategory(),
                setting.getDescription(),
                setting.isEditable(),
                setting.getUpdatedAt());
    }
}
