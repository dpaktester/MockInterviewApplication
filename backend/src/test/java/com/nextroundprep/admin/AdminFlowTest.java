package com.nextroundprep.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.audit.entity.AuditEvent;
import com.nextroundprep.audit.entity.AuditOutcome;
import com.nextroundprep.audit.repository.AuditEventRepository;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.settings.dto.SettingUpdateRequest;
import com.nextroundprep.settings.entity.ApplicationSetting;
import com.nextroundprep.settings.entity.SettingValueType;
import com.nextroundprep.settings.repository.ApplicationSettingRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * The administrator surface: platform statistics, the audit viewer and runtime
 * settings.
 *
 * <p>One property of the audit module shapes how these tests are written.
 * {@link AuditService} writes in a {@code REQUIRES_NEW} transaction so that a
 * rolled-back action still leaves its attempt on record; that is exactly the
 * behaviour wanted in production, but it means audit rows written here survive
 * the test's own rollback. Nothing below asserts on a total row count for that
 * reason — every assertion is scoped to an event type unique to the test that
 * wrote it.
 */
class AdminFlowTest extends AbstractWebTest {

    private static final String SETTINGS_URL = "/api/v1/admin/settings";

    @Autowired private AuditService auditService;
    @Autowired private AuditEventRepository auditEvents;
    @Autowired private ApplicationSettingRepository settings;

    private User admin;
    private User candidate;

    @BeforeEach
    void seedPeople() {
        admin = createUser("admin-stats@example.com", RoleCode.ROLE_ADMIN);
        candidate = createUser("candidate-stats@example.com", RoleCode.ROLE_CANDIDATE);
    }

    private void seedSetting(String key, String value, SettingValueType type, boolean editable) {
        ApplicationSetting setting = new ApplicationSetting(key, value, type, "TEST");
        setting.setDescription("Seeded by AdminFlowTest");
        setting.setEditable(editable);
        settings.save(setting);
    }

    private static String uniqueType(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private AuditEvent findWritten(String eventType) {
        return auditEvents.findAll().stream()
                .filter(event -> eventType.equals(event.getEventType()))
                .findFirst()
                .orElseThrow();
    }

    // --- statistics -------------------------------------------------------

    @Test
    @DisplayName("Statistics count the accounts that exist and break them down by role")
    void statsCountUsers() throws Exception {
        String body =
                mockMvc
                        .perform(get("/api/v1/admin/stats").with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        assertThat(json.get("totalUsers").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(json.get("usersByRole").get(RoleCode.ROLE_ADMIN.name()).asLong())
                .isGreaterThanOrEqualTo(1);
        assertThat(json.get("usersByRole").get(RoleCode.ROLE_CANDIDATE.name()).asLong())
                .isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Statistics expose every counter the dashboard renders")
    void statsShapeIsComplete() throws Exception {
        mockMvc
                .perform(get("/api/v1/admin/stats").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuestions").exists())
                .andExpect(jsonPath("$.questionsByReviewStatus").exists())
                .andExpect(jsonPath("$.totalSessions").exists())
                .andExpect(jsonPath("$.sessionsByStatus").exists())
                .andExpect(jsonPath("$.completedSessions").exists())
                .andExpect(jsonPath("$.totalCodeSubmissions").exists())
                .andExpect(jsonPath("$.weakestCoverage").isArray())
                .andExpect(jsonPath("$.auditEventsLast24h").exists());
    }

    @Test
    @DisplayName("A candidate cannot read platform statistics")
    void statsRejectNonAdmin() throws Exception {
        mockMvc
                .perform(get("/api/v1/admin/stats").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An anonymous caller cannot read platform statistics")
    void statsRejectAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/admin/stats")).andExpect(status().isUnauthorized());
    }

    // --- audit log --------------------------------------------------------

    @Test
    @DisplayName("Audit events are filtered by event type")
    void auditFilterByType() throws Exception {
        UUID resourceId = UUID.randomUUID();
        String type = uniqueType("TEST_EVENT");
        auditService.recordAs(
                admin.getId(), admin.getEmail(), type, AuditOutcome.SUCCESS, "thing", resourceId, Map.of());

        String body =
                mockMvc
                        .perform(get("/api/v1/admin/audit-events").param("eventType", type).with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        JsonNode content = objectMapper.readTree(body).get("content");
        assertThat(content).hasSize(1);
        assertThat(content.get(0).get("eventType").asText()).isEqualTo(type);
        assertThat(content.get(0).get("resourceId").asText()).isEqualTo(resourceId.toString());
        assertThat(content.get(0).get("actorEmail").asText()).isEqualTo(admin.getEmail());
    }

    @Test
    @DisplayName("Audit events are filtered by actor")
    void auditFilterByActor() throws Exception {
        String type = uniqueType("TEST_ACTOR");
        auditService.recordAs(
                admin.getId(), admin.getEmail(), type, AuditOutcome.SUCCESS, "thing", null, Map.of());
        auditService.recordAs(
                candidate.getId(), candidate.getEmail(), type, AuditOutcome.DENIED, "thing", null, Map.of());

        String body =
                mockMvc
                        .perform(
                                get("/api/v1/admin/audit-events")
                                        .param("eventType", type)
                                        .param("actorUserId", candidate.getId().toString())
                                        .with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        JsonNode content = objectMapper.readTree(body).get("content");
        assertThat(content).hasSize(1);
        assertThat(content.get(0).get("outcome").asText()).isEqualTo("DENIED");
    }

    @Test
    @DisplayName("The audit viewer pages its results")
    void auditPages() throws Exception {
        String type = uniqueType("TEST_PAGE");
        for (int i = 0; i < 5; i++) {
            auditService.recordAs(
                    admin.getId(), admin.getEmail(), type, AuditOutcome.SUCCESS, "thing", i, Map.of());
        }

        String body =
                mockMvc
                        .perform(
                                get("/api/v1/admin/audit-events")
                                        .param("eventType", type)
                                        .param("page", "0")
                                        .param("size", "2")
                                        .with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        assertThat(json.get("content")).hasSize(2);
        assertThat(json.get("totalElements").asLong()).isEqualTo(5);
    }

    @Test
    @DisplayName("Known event types are listed for the filter dropdown")
    void auditTypesAreListed() throws Exception {
        String type = uniqueType("TEST_TYPES");
        auditService.recordAs(
                admin.getId(), admin.getEmail(), type, AuditOutcome.SUCCESS, "thing", null, Map.of());

        String body =
                mockMvc
                        .perform(get("/api/v1/admin/audit-events/types").with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat(objectMapper.readValue(body, String[].class)).contains(type);
    }

    @Test
    @DisplayName("A candidate cannot read the audit log")
    void auditRejectsNonAdmin() throws Exception {
        mockMvc
                .perform(get("/api/v1/admin/audit-events").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Secrets handed to the audit service are never written to the table")
    void auditRedactsSensitiveDetails() {
        String type = uniqueType("TEST_REDACT");
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("refreshToken", "rt-should-not-appear");
        nested.put("note", "kept");

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("password", "hunter2-should-not-appear");
        details.put("newPassword", "also-should-not-appear");
        details.put("apiKey", "key-should-not-appear");
        details.put("expectedOutput", "42-should-not-appear");
        details.put("email", "visible@example.com");
        details.put("nested", nested);

        auditService.recordAs(
                admin.getId(), admin.getEmail(), type, AuditOutcome.SUCCESS, "thing", null, details);

        AuditEvent written = findWritten(type);
        assertThat(written.getDetailsJson()).doesNotContain("should-not-appear");
        assertThat(written.getDetailsJson()).contains("visible@example.com", "kept");
    }

    @Test
    @DisplayName("A long detail value is truncated rather than stored whole")
    void auditTruncatesLongValues() {
        String type = uniqueType("TEST_TRUNC");
        auditService.recordAs(
                admin.getId(),
                admin.getEmail(),
                type,
                AuditOutcome.SUCCESS,
                "thing",
                null,
                Map.of("note", "x".repeat(5_000)));

        assertThat(findWritten(type).getDetailsJson()).hasSizeLessThan(1_000);
    }

    // --- settings ---------------------------------------------------------

    @Test
    @DisplayName("Settings are listed and can be narrowed to one category")
    void settingsAreListed() throws Exception {
        seedSetting("test.alpha", "1", SettingValueType.INTEGER, true);

        String body =
                mockMvc
                        .perform(get(SETTINGS_URL).param("category", "TEST").with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        assertThat(json).isNotEmpty();
        json.forEach(node -> assertThat(node.get("category").asText()).isEqualTo("TEST"));
    }

    @Test
    @DisplayName("An editable setting can be updated and the change is audited")
    void settingUpdateSucceeds() throws Exception {
        seedSetting("test.count", "10", SettingValueType.INTEGER, true);

        mockMvc
                .perform(
                        put(SETTINGS_URL + "/test.count")
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SettingUpdateRequest("25"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("25"));

        assertThat(settings.findByKey("test.count").orElseThrow().getValue()).isEqualTo("25");
        assertThat(
                        auditEvents.findAll().stream()
                                .anyMatch(
                                        event ->
                                                "SETTING_UPDATED".equals(event.getEventType())
                                                        && "test.count".equals(event.getResourceId())))
                .isTrue();
    }

    @Test
    @DisplayName("A value that does not match the declared type is rejected")
    void settingUpdateRejectsWrongType() throws Exception {
        seedSetting("test.integer", "10", SettingValueType.INTEGER, true);

        mockMvc
                .perform(
                        put(SETTINGS_URL + "/test.integer")
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SettingUpdateRequest("not-a-number"))))
                .andExpect(status().isBadRequest());

        assertThat(settings.findByKey("test.integer").orElseThrow().getValue()).isEqualTo("10");
    }

    @Test
    @DisplayName("Malformed JSON is rejected for a JSON setting")
    void settingUpdateRejectsBadJson() throws Exception {
        seedSetting("test.json", "[]", SettingValueType.JSON, true);

        mockMvc
                .perform(
                        put(SETTINGS_URL + "/test.json")
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SettingUpdateRequest("{not valid"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A setting flagged non-editable cannot be changed through the API")
    void settingUpdateRejectsLockedSetting() throws Exception {
        seedSetting("test.locked", "true", SettingValueType.BOOLEAN, false);

        mockMvc
                .perform(
                        put(SETTINGS_URL + "/test.locked")
                                .with(as(admin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SettingUpdateRequest("false"))))
                .andExpect(status().isBadRequest());

        assertThat(settings.findByKey("test.locked").orElseThrow().getValue()).isEqualTo("true");
    }

    @Test
    @DisplayName("An unknown setting key is a 404")
    void settingUnknownKeyIsNotFound() throws Exception {
        mockMvc
                .perform(get(SETTINGS_URL + "/test.does-not-exist").with(as(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A candidate can neither read nor write settings")
    void settingsRejectNonAdmin() throws Exception {
        seedSetting("test.guarded", "1", SettingValueType.INTEGER, true);

        mockMvc.perform(get(SETTINGS_URL).with(as(candidate))).andExpect(status().isForbidden());
        mockMvc
                .perform(
                        put(SETTINGS_URL + "/test.guarded")
                                .with(as(candidate))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(new SettingUpdateRequest("2"))))
                .andExpect(status().isForbidden());
    }
}
