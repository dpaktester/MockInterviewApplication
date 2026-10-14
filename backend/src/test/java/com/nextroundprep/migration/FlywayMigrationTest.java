package com.nextroundprep.migration;

import static org.assertj.core.api.Assertions.assertThat;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Runs the real Flyway migrations against a real PostgreSQL server.
 *
 * <p><b>Why this test exists.</b> Every other test in this project runs on H2
 * with Hibernate-generated DDL, because H2 starts in milliseconds. The price is
 * that H2 never sees {@code db/migration}: it cannot parse {@code CREATE
 * EXTENSION pgcrypto}, nor {@code UUID PRIMARY KEY DEFAULT gen_random_uuid()},
 * nor partial unique indexes. So a typo in a migration - a misspelt column, a
 * foreign key to a code that was never inserted, a violated CHECK - would pass
 * the entire suite and only surface on a real deployment.
 *
 * <p><b>Why not Testcontainers.</b> Testcontainers needs a Docker daemon.
 * {@link EmbeddedPostgres} unpacks a genuine PostgreSQL 16 binary and runs it
 * as a child process, so this runs on a laptop with no container runtime at
 * all. The server is started once for the class and torn down after.
 *
 * <p>This also covers the reference data (V14, V15) and the dev-only demo seed,
 * which are otherwise unexecuted SQL: the assertions below check that the
 * taxonomy actually landed rather than silently doing nothing through
 * {@code ON CONFLICT DO NOTHING}.
 */
@DisplayName("Flyway migrations against real PostgreSQL")
class FlywayMigrationTest {

    private static final String[] LOCATIONS = {"classpath:db/migration", "classpath:db/seed"};

    private static EmbeddedPostgres postgres;
    private static DataSource dataSource;
    private static MigrateResult migrateResult;

    @BeforeAll
    static void startPostgresAndMigrate() throws Exception {
        postgres = EmbeddedPostgres.builder().start();
        dataSource = postgres.getPostgresDatabase();
        migrateResult = flyway().migrate();
    }

    @AfterAll
    static void stopPostgres() throws Exception {
        if (postgres != null) {
            postgres.close();
        }
    }

    /**
     * Both locations: production reference data and the dev-only demo seed. If
     * the demo seed is broken that is just as much a build failure, because it
     * is what every developer and the docker-compose stack boots with.
     */
    private static Flyway flyway() {
        return Flyway.configure().dataSource(dataSource).locations(LOCATIONS).load();
    }

    @Test
    @DisplayName("every migration applies cleanly and in order")
    void migrationsApply() {
        assertThat(migrateResult.success).isTrue();
        assertThat(migrateResult.migrationsExecuted).isGreaterThanOrEqualTo(15);
    }

    @Test
    @DisplayName("a second migrate is a no-op, so the checksums are stable")
    void migrationsAreIdempotent() {
        MigrateResult second = flyway().migrate();

        assertThat(second.success).isTrue();
        assertThat(second.migrationsExecuted).isZero();
    }

    @Test
    @DisplayName("Flyway validation passes, so no applied migration was edited afterwards")
    void validatePasses() {
        flyway().validate();
    }

    @Test
    @DisplayName("the four platform roles are present")
    void rolesSeeded() {
        assertThat(strings("SELECT code FROM roles ORDER BY code"))
                .containsExactlyInAnyOrder(
                        "ROLE_ADMIN", "ROLE_CANDIDATE", "ROLE_ORG_MANAGER", "ROLE_RECRUITER");
    }

    @Test
    @DisplayName("the job taxonomy is populated")
    void taxonomySeeded() {
        assertThat(count("job_families")).isGreaterThanOrEqualTo(7);
        assertThat(count("job_roles")).isGreaterThanOrEqualTo(40);
        assertThat(count("skill_categories")).isGreaterThanOrEqualTo(10);
        assertThat(count("skills")).isGreaterThanOrEqualTo(150);
        assertThat(count("skill_aliases")).isGreaterThanOrEqualTo(30);
        assertThat(count("role_skill_requirements")).isGreaterThanOrEqualTo(100);
    }

    @Test
    @DisplayName("no job family or skill category was seeded empty")
    void taxonomyHasNoEmptyBranches() {
        // The FK and NOT NULL already guarantee no orphans in the child
        // direction. The interesting failure is the other way round: a family
        // or category that the seed created a heading for and then never
        // filled, which shows up in the wizard as an empty dropdown.
        assertThat(
                        strings(
                                "SELECT f.code FROM job_families f WHERE NOT EXISTS"
                                        + " (SELECT 1 FROM job_roles r WHERE r.job_family_id = f.id)"))
                .as("job families with no roles")
                .isEmpty();
        assertThat(
                        strings(
                                "SELECT c.code FROM skill_categories c WHERE NOT EXISTS"
                                        + " (SELECT 1 FROM skills s WHERE s.skill_category_id = c.id)"))
                .as("skill categories with no skills")
                .isEmpty();
    }

    @Test
    @DisplayName("every seeded job role has at least one CORE skill requirement")
    void everyRoleIsAssessable() {
        // A role with no CORE skill cannot drive question selection: the
        // wizard would offer it and then produce an empty assessment.
        assertThat(
                        strings(
                                "SELECT r.code FROM job_roles r WHERE NOT EXISTS (SELECT 1 FROM"
                                    + " role_skill_requirements q WHERE q.job_role_id = r.id AND"
                                    + " q.importance = 'CORE')"))
                .as("job roles with no CORE skill")
                .isEmpty();
    }

    @Test
    @DisplayName("experience bands tile the range without gaps or overlaps")
    void experienceBandsAreContiguous() {
        List<String> boundaries =
                strings(
                        "SELECT min_months || '/' || COALESCE(max_months::text, 'inf')"
                                + " FROM experience_bands ORDER BY min_months");

        assertThat(boundaries).isNotEmpty();
        // Bands are [min, max): the upper bound of one is the lower of the next.
        Integer previousMax = null;
        for (String boundary : boundaries) {
            String[] parts = boundary.split("/");
            int min = Integer.parseInt(parts[0]);
            if (previousMax != null) {
                assertThat(min)
                        .as("band starting at %d leaves a gap or overlap", min)
                        .isEqualTo(previousMax);
            }
            previousMax = "inf".equals(parts[1]) ? null : Integer.parseInt(parts[1]);
        }
        assertThat(previousMax).as("the highest band must be open-ended").isNull();
    }

    @Test
    @DisplayName("behavioral rubrics are present and all marked on the same scale")
    void rubricsSeeded() {
        assertThat(count("behavioral_rubrics")).isGreaterThanOrEqualTo(10);
        assertThat(count("behavioral_rubrics WHERE max_score <> 5.00")).isZero();
        assertThat(count("behavioral_rubrics WHERE criteria_json IS NULL")).isZero();
    }

    @Test
    @DisplayName("role skill requirements use only the permitted importance and proficiency values")
    void requirementVocabularyIsValid() {
        assertThat(
                        count(
                                "role_skill_requirements WHERE importance NOT IN"
                                        + " ('CORE','SECONDARY','NICE_TO_HAVE')"))
                .isZero();
        assertThat(
                        count(
                                "role_skill_requirements WHERE min_proficiency IS NOT NULL AND"
                                    + " min_proficiency NOT IN"
                                    + " ('BEGINNER','INTERMEDIATE','ADVANCED','EXPERT')"))
                .isZero();
    }

    @Test
    @DisplayName("default application settings are present")
    void settingsSeeded() {
        assertThat(count("application_settings")).isPositive();
    }

    private static long count(String fromClause) {
        return number("SELECT count(*) FROM " + fromClause);
    }

    private static long number(String sql) {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        } catch (Exception e) {
            throw new IllegalStateException("Query failed: " + sql, e);
        }
    }

    private static List<String> strings(String sql) {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery(sql)) {
            List<String> values = new ArrayList<>();
            while (rs.next()) {
                values.add(rs.getString(1));
            }
            return values;
        } catch (Exception e) {
            throw new IllegalStateException("Query failed: " + sql, e);
        }
    }
}
