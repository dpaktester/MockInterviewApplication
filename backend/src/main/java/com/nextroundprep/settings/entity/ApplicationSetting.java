package com.nextroundprep.settings.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A runtime-editable application setting (spec 12, page 28).
 *
 * <p>Secrets are deliberately not modelled here. Anything that would be
 * dangerous to read back over an admin API — database passwords, JWT keys,
 * runner tokens — comes from the environment and never touches this table.
 */
@Entity
@Table(name = "application_settings")
public class ApplicationSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "setting_key", nullable = false, length = 120, updatable = false)
    private String key;

    @Column(name = "setting_value", columnDefinition = "text")
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 20)
    private SettingValueType valueType = SettingValueType.STRING;

    @Column(name = "category", nullable = false, length = 60)
    private String category = "GENERAL";

    @Column(name = "description", length = 1000)
    private String description;

    /** A setting the platform depends on structurally is shown but locked. */
    @Column(name = "editable", nullable = false)
    private boolean editable = true;

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ApplicationSetting() {}

    public ApplicationSetting(String key, String value, SettingValueType valueType, String category) {
        this.key = key;
        this.value = value;
        this.valueType = valueType;
        this.category = category;
    }

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getKey() {
        return key;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public SettingValueType getValueType() {
        return valueType;
    }

    public void setValueType(SettingValueType valueType) {
        this.valueType = valueType;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEditable() {
        return editable;
    }

    public void setEditable(boolean editable) {
        this.editable = editable;
    }

    public UUID getUpdatedByUserId() {
        return updatedByUserId;
    }

    public void setUpdatedByUserId(UUID updatedByUserId) {
        this.updatedByUserId = updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
