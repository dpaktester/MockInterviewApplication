package com.nextroundprep.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.nextroundprep.catalog.entity.ExperienceBand;
import com.nextroundprep.catalog.entity.ProficiencyLevel;
import com.nextroundprep.catalog.entity.RoleSkillRequirement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The half-open boundary rule {@code min <= total < max}.
 *
 * <p>The specification describes ranges like "more than 3 to 6 years" without
 * saying which endpoint is inclusive. Getting this wrong puts a candidate with
 * exactly 36 months into two bands or into none, so the convention is pinned
 * here rather than left to each caller.
 */
class ExperienceBandTest {

    @ParameterizedTest
    @CsvSource({
        "0,  true",
        "1,  true",
        "35, true",
        "36, false", // the upper bound is exclusive
        "37, false"
    })
    @DisplayName("a closed band covers its lower bound but not its upper")
    void closedBandBoundaries(int months, boolean expected) {
        ExperienceBand junior = new ExperienceBand("JUNIOR", "Junior", "Junior", 0, 36);

        assertThat(junior.covers(months)).isEqualTo(expected);
    }

    @Test
    @DisplayName("an open-ended band covers everything from its lower bound upward")
    void openEndedBand() {
        ExperienceBand principal = new ExperienceBand("PRINCIPAL", "Principal", "Principal", 144, null);

        assertThat(principal.covers(143)).isFalse();
        assertThat(principal.covers(144)).isTrue();
        assertThat(principal.covers(10_000)).isTrue();
    }

    @Test
    @DisplayName("adjacent bands tile the range exactly once")
    void adjacentBandsDoNotOverlapOrGap() {
        ExperienceBand junior = new ExperienceBand("JUNIOR", "Junior", "Junior", 0, 36);
        ExperienceBand mid = new ExperienceBand("MID", "Mid", "Mid", 36, 72);

        for (int months = 0; months < 72; months++) {
            assertThat(junior.covers(months) ^ mid.covers(months))
                    .as("month %d must belong to exactly one band", months)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("role skill requirements use the same half-open window")
    void requirementWindowMatchesBandConvention() {
        RoleSkillRequirement requirement = new RoleSkillRequirement(null, null);
        requirement.setMinExperienceMonths(24);
        requirement.setMaxExperienceMonths(60);

        assertThat(requirement.appliesTo(23)).isFalse();
        assertThat(requirement.appliesTo(24)).isTrue();
        assertThat(requirement.appliesTo(59)).isTrue();
        assertThat(requirement.appliesTo(60)).isFalse();
    }

    @Test
    @DisplayName("a requirement with no upper bound is open-ended")
    void requirementWithoutMaxIsOpenEnded() {
        RoleSkillRequirement requirement = new RoleSkillRequirement(null, null);
        requirement.setMinExperienceMonths(0);

        assertThat(requirement.appliesTo(0)).isTrue();
        assertThat(requirement.appliesTo(500)).isTrue();
    }

    @Test
    @DisplayName("proficiency levels compare in declaration order")
    void proficiencyIsOrdered() {
        assertThat(ProficiencyLevel.EXPERT.atLeast(ProficiencyLevel.BEGINNER)).isTrue();
        assertThat(ProficiencyLevel.INTERMEDIATE.atLeast(ProficiencyLevel.INTERMEDIATE)).isTrue();
        assertThat(ProficiencyLevel.BEGINNER.atLeast(ProficiencyLevel.ADVANCED)).isFalse();
    }
}
