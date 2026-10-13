package com.nextroundprep.settings.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.settings.dto.SettingResponse;
import com.nextroundprep.settings.dto.SettingUpdateRequest;
import com.nextroundprep.settings.entity.ApplicationSetting;
import com.nextroundprep.settings.entity.SettingValueType;
import com.nextroundprep.settings.repository.ApplicationSettingRepository;
import com.nextroundprep.security.AppUserPrincipal;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads and updates runtime settings.
 *
 * <p>A value is validated against its declared type before it is stored, so a
 * typo in the admin UI fails immediately with a field error rather than at
 * the point some scheduled job tries to parse it.
 */
@Service
public class SettingsService {

    private final ApplicationSettingRepository settings;
    private final AuditService audit;
    private final ObjectMapper objectMapper;

    public SettingsService(
            ApplicationSettingRepository settings, AuditService audit, ObjectMapper objectMapper) {
        this.settings = settings;
        this.audit = audit;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<SettingResponse> list(String category) {
        List<ApplicationSetting> rows =
                category == null || category.isBlank()
                        ? settings.findAllByOrderByCategoryAscKeyAsc()
                        : settings.findByCategoryOrderByKeyAsc(
                                category.trim().toUpperCase(Locale.ROOT));
        return rows.stream().map(SettingResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SettingResponse get(String key) {
        return SettingResponse.from(require(key));
    }

    @Transactional
    public SettingResponse update(String key, SettingUpdateRequest request, AppUserPrincipal actor) {
        ApplicationSetting setting = require(key);

        if (!setting.isEditable()) {
            throw ValidationException.field("key", "This setting is not editable at runtime");
        }

        String value = request.value() == null ? null : request.value().trim();
        validate(setting, value);

        String previous = setting.getValue();
        setting.setValue(value);
        setting.setUpdatedByUserId(actor == null ? null : actor.id());
        ApplicationSetting saved = settings.save(setting);

        Map<String, Object> details = new HashMap<>();
        details.put("key", key);
        details.put("previousValue", previous);
        details.put("newValue", value);
        audit.success("SETTING_UPDATED", "ApplicationSetting", key, details);

        return SettingResponse.from(saved);
    }

    /** Typed read for application code. Returns empty when unset. */
    @Transactional(readOnly = true)
    public Optional<String> value(String key) {
        return settings.findByKey(key)
                .map(ApplicationSetting::getValue)
                .filter(v -> v != null && !v.isBlank());
    }

    private ApplicationSetting require(String key) {
        return settings.findByKey(key).orElseThrow(() -> NotFoundException.of("Setting"));
    }

    private void validate(ApplicationSetting setting, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        SettingValueType type = setting.getValueType();
        try {
            switch (type) {
                case INTEGER -> Long.parseLong(value);
                case DECIMAL -> new BigDecimal(value);
                case BOOLEAN -> requireBoolean(value);
                case JSON -> objectMapper.readTree(value);
                case STRING -> {
                    /* anything goes */
                }
            }
        } catch (ValidationException e) {
            throw e;
        } catch (Exception e) {
            throw ValidationException.field(
                    "value", "Value is not a valid " + type.name().toLowerCase(Locale.ROOT));
        }
    }

    private void requireBoolean(String value) {
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw ValidationException.field("value", "Value must be true or false");
        }
    }
}
