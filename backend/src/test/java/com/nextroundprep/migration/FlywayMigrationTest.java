package com.nextroundprep.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nextroundprep.question.service.QuestionContentHasher;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
        postgres = EmbeddedPostgres.builder()
                // The default 10s window is not enough on a cold or loaded Windows
                // machine, where the first start also unpacks the server binaries.
                .setPGStartupWait(Duration.ofMinutes(2))
                .start();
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
    @DisplayName("the sample question bank is approved, typed and option-complete")
    void sampleQuestionsSeeded() {
        assertThat(count("questions")).isGreaterThanOrEqualTo(60);
        assertThat(count("questions WHERE review_status <> 'APPROVED'"))
                .as("a seeded question that is not approved is invisible to the selection engine")
                .isZero();

        // An MCQ with no options, or with no correct option, is unanswerable
        // and unscoreable. Both are silent failures at runtime.
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM questions q WHERE q.question_type IN"
                                    + " ('MCQ_SINGLE','MCQ_MULTI','TRUE_FALSE') AND NOT EXISTS"
                                    + " (SELECT 1 FROM question_options o WHERE o.question_id ="
                                    + " q.id AND o.is_correct)"))
                .as("choice questions with no correct option")
                .isEmpty();
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM questions q JOIN question_options o ON"
                                    + " o.question_id = q.id WHERE q.question_type = 'MCQ_SINGLE'"
                                    + " AND o.is_correct GROUP BY q.public_ref HAVING count(*) > 1"))
                .as("single-answer questions with more than one correct option")
                .isEmpty();

        // Behavioral answers cannot be auto-scored, so one without a rubric
        // leaves the reviewer a free-text box and nothing to mark against.
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM questions q WHERE q.question_type IN"
                                    + " ('BEHAVIORAL','SITUATIONAL','LEADERSHIP_SCENARIO') AND NOT"
                                    + " EXISTS (SELECT 1 FROM question_behavioral_rubrics b WHERE"
                                    + " b.question_id = q.id)"))
                .as("behavioral questions with no rubric attached")
                .isEmpty();
    }

    @Test
    @DisplayName("seeded content hashes match QuestionContentHasher exactly")
    void seededHashesMatchTheApplicationHasher() {
        // The seed computes content_hash and normalized_text in SQL because
        // the columns are NOT NULL and uniquely indexed. If that SQL drifts
        // from the Java, nothing fails loudly: the application simply stops
        // recognising a seeded question as a duplicate of itself, and an
        // administrator can re-add it by hand. This is the test that pins the
        // two implementations together.
        QuestionContentHasher hasher = new QuestionContentHasher();

        List<String> rows =
                strings(
                        "SELECT q.public_ref || '|' || q.primary_skill_id || '|' || q.content_hash"
                            + " || '|' || q.normalized_text || '|' || q.question_text FROM"
                            + " questions q");

        assertThat(rows).isNotEmpty();
        for (String row : rows) {
            String[] parts = row.split("\\|", 5);
            String publicRef = parts[0];
            UUID skillId = UUID.fromString(parts[1]);
            String storedHash = parts[2];
            String storedNormalized = parts[3];
            String questionText = parts[4];

            assertThat(storedNormalized)
                    .as("normalized_text for %s", publicRef)
                    .isEqualTo(hasher.normalize(questionText));
            assertThat(storedHash)
                    .as("content_hash for %s", publicRef)
                    .isEqualTo(hasher.hash(skillId, questionText));
        }
    }

    @Test
    @DisplayName("every seeded coding challenge is runnable and gradeable")
    void codingChallengesSeeded() {
        assertThat(count("coding_challenges")).isGreaterThanOrEqualTo(10);

        // A challenge with no enabled language cannot be opened in the IDE,
        // and one with no hidden test case is graded entirely on the examples
        // printed next to the editor.
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM coding_challenges c JOIN questions q ON"
                                    + " q.id = c.question_id WHERE NOT EXISTS (SELECT 1 FROM"
                                    + " coding_challenge_languages l WHERE l.coding_challenge_id ="
                                    + " c.id AND l.enabled)"))
                .as("coding challenges with no enabled language")
                .isEmpty();
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM coding_challenges c JOIN questions q ON"
                                    + " q.id = c.question_id WHERE NOT EXISTS (SELECT 1 FROM"
                                    + " coding_test_cases t WHERE t.coding_challenge_id = c.id AND"
                                    + " t.visibility = 'HIDDEN')"))
                .as("coding challenges with no hidden test case")
                .isEmpty();
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM coding_challenges c JOIN questions q ON"
                                    + " q.id = c.question_id WHERE NOT EXISTS (SELECT 1 FROM"
                                    + " coding_test_cases t WHERE t.coding_challenge_id = c.id AND"
                                    + " t.visibility = 'PUBLIC')"))
                .as("coding challenges with no visible example")
                .isEmpty();

        // A SQL challenge without its scratch schema has nothing to run
        // against; a non-SQL challenge carrying one is a copy-paste mistake.
        assertThat(
                        strings(
                                "SELECT q.public_ref FROM coding_challenges c JOIN questions q ON"
                                    + " q.id = c.question_id WHERE (c.challenge_kind = 'SQL') <>"
                                    + " (c.sql_schema_setup IS NOT NULL)"))
                .as("SQL schema setup present exactly on the SQL challenges")
                .isEmpty();

        // Starter code that already solves the problem would be scored as the
        // candidate's work.
        assertThat(
                        strings(
                                "SELECT l.language FROM coding_challenge_languages l WHERE"
                                    + " l.starter_code IS NULL OR length(btrim(l.starter_code)) ="
                                    + " 0"))
                .as("offered languages with no starter code")
                .isEmpty();

        assertThat(count("reference_solutions")).isGreaterThanOrEqualTo(10);
    }

    @Test
    @DisplayName("sample assessment templates are internally consistent")
    void assessmentTemplatesSeeded() {
        assertThat(count("assessment_templates")).isGreaterThanOrEqualTo(6);

        // A template whose sections overrun its own clock is a configuration
        // error the engine does not catch, so the examples must not show one.
        assertThat(
                        strings(
                                "SELECT t.name FROM assessment_templates t JOIN (SELECT"
                                    + " template_id, sum(duration_minutes) AS total FROM"
                                    + " assessment_sections GROUP BY template_id) s ON s.template_id"
                                    + " = t.id WHERE s.total <> t.total_duration_minutes"))
                .as("templates whose section durations do not sum to the template duration")
                .isEmpty();

        assertThat(
                        strings(
                                "SELECT name FROM assessment_templates t WHERE NOT EXISTS (SELECT 1"
                                    + " FROM assessment_sections s WHERE s.template_id = t.id)"))
                .as("templates with no sections")
                .isEmpty();

        // A section type carrying no weight would produce questions that
        // cannot affect the score, and a weighted type with no section would
        // leave part of the score unreachable.
        assertThat(
                        strings(
                                "SELECT t.name || '/' || s.section_type FROM assessment_templates t"
                                    + " JOIN assessment_sections s ON s.template_id = t.id WHERE"
                                    + " (s.section_type = 'OBJECTIVE' AND t.objective_weight = 0) OR"
                                    + " (s.section_type = 'CODING' AND t.coding_weight = 0) OR"
                                    + " (s.section_type = 'BEHAVIORAL' AND t.behavioral_weight = 0)"))
                .as("sections of a type the template gives no weight to")
                .isEmpty();
        assertThat(
                        strings(
                                "SELECT t.name || '/' || w.section_type FROM assessment_templates t"
                                    + " CROSS JOIN (VALUES ('OBJECTIVE'), ('CODING'),"
                                    + " ('BEHAVIORAL')) AS w (section_type) WHERE CASE"
                                    + " w.section_type WHEN 'OBJECTIVE' THEN t.objective_weight WHEN"
                                    + " 'CODING' THEN t.coding_weight ELSE t.behavioral_weight END >"
                                    + " 0 AND NOT EXISTS (SELECT 1 FROM assessment_sections s WHERE"
                                    + " s.template_id = t.id AND s.section_type = w.section_type)"))
                .as("weighted section types with no section to fill them")
                .isEmpty();

        // The skill codes in skill_filter_json are written by hand. A typo is
        // silent until someone wires the filter up and the section empties.
        assertThat(
                        strings(
                                "SELECT DISTINCT code FROM assessment_sections s CROSS JOIN LATERAL"
                                    + " jsonb_array_elements_text(s.skill_filter_json::jsonb ->"
                                    + " 'skills') AS f (code) WHERE NOT EXISTS (SELECT 1 FROM skills"
                                    + " k WHERE k.code = f.code)"))
                .as("skill codes referenced by a section that do not exist in the catalog")
                .isEmpty();
    }

    @Test
    @DisplayName("the seed helper functions do not survive the migration")
    void seedHelpersAreDropped() {
        // They exist only to mirror QuestionContentHasher for the duration of
        // one migration. Left behind, they are a second definition of the
        // duplicate rule for someone to find later and trust.
        assertThat(
                        strings(
                                "SELECT proname FROM pg_proc WHERE proname LIKE 'nrp_seed_%'"))
                .isEmpty();
    }

    @Test
    @DisplayName("default application settings are present")
    void settingsSeeded() {
        assertThat(count("application_settings")).isPositive();
    }

    @Test
    @DisplayName("the four demo accounts exist, one role each")
    void demoAccountsSeeded() {
        assertThat(strings("SELECT email FROM users ORDER BY email"))
                .containsExactly(
                        "admin@nextroundprep.dev",
                        "candidate@nextroundprep.dev",
                        "manager@nextroundprep.dev",
                        "recruiter@nextroundprep.dev");

        assertThat(
                        strings(
                                "SELECT u.email || '=' || r.code FROM users u JOIN user_roles ur"
                                    + " ON ur.user_id = u.id JOIN roles r ON r.id = ur.role_id"
                                    + " ORDER BY u.email"))
                .containsExactly(
                        "admin@nextroundprep.dev=ROLE_ADMIN",
                        "candidate@nextroundprep.dev=ROLE_CANDIDATE",
                        "manager@nextroundprep.dev=ROLE_ORG_MANAGER",
                        "recruiter@nextroundprep.dev=ROLE_RECRUITER");
    }

    @Test
    @DisplayName("demo passwords are BCrypt at the cost the application uses")
    void demoPasswordsUseTheConfiguredCost() {
        // A hash at a different cost would still authenticate, so a mismatch
        // here is invisible at runtime and silently weakens the demo away
        // from the production setting in SecurityConfig.
        assertThat(count("users WHERE password_hash NOT LIKE '$2a$12$%'")).isZero();
    }

    @Test
    @DisplayName("the demo admin has no home organisation")
    void demoAdminIsCrossOrganisation() {
        // Platform administration is cross-organisation (spec 16). Giving the
        // admin a home organisation is the easiest way to write an
        // authorisation bug that only appears once a second org exists.
        assertThat(
                        count(
                                "users WHERE email = 'admin@nextroundprep.dev' AND organization_id"
                                        + " IS NOT NULL"))
                .isZero();
        assertThat(
                        count(
                                "users WHERE email <> 'admin@nextroundprep.dev' AND"
                                        + " organization_id IS NULL"))
                .isZero();
    }

    @Test
    @DisplayName("the demo candidate's experience sits inside a band, not on a seam")
    void demoCandidateAvoidsBandBoundaries() {
        // A fixture sitting exactly on a boundary would make a genuine
        // off-by-one in band selection look like correct behaviour.
        long months =
                number(
                        "SELECT p.total_experience_months FROM candidate_profiles p JOIN users u ON"
                            + " u.id = p.user_id WHERE u.email = 'candidate@nextroundprep.dev'");

        assertThat(count("experience_bands WHERE min_months = " + months)).isZero();
        assertThat(count("experience_bands WHERE max_months = " + months)).isZero();
        assertThat(
                        count(
                                "experience_bands WHERE min_months <= "
                                        + months
                                        + " AND (max_months IS NULL OR max_months > "
                                        + months
                                        + ")"))
                .as("the demo candidate must fall in exactly one band")
                .isEqualTo(1);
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
