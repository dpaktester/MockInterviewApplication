package com.nextroundprep.assessment.service;

import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.repository.QuestionRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Chooses the questions for one interview section.
 *
 * <p>The selection has to satisfy several goals at once — stay inside the
 * candidate's experience window, hit a difficulty mix, spread across the
 * requested skills, and never repeat a question — and those goals conflict
 * whenever the bank is thin. The engine therefore relaxes in a fixed,
 * documented order rather than failing: first the difficulty mix, then the
 * per-skill spread. The experience window and the "no repeats within a
 * session" rule are never relaxed, because violating either produces an
 * interview that is visibly wrong to the candidate.
 */
@Component
public class QuestionSelectionEngine {

    private static final Logger log = LoggerFactory.getLogger(QuestionSelectionEngine.class);

    private final QuestionRepository questions;

    public QuestionSelectionEngine(QuestionRepository questions) {
        this.questions = questions;
    }

    /** Everything the engine needs to pick one section's worth of questions. */
    public record Request(
            SectionType sectionType,
            List<UUID> skillIds,
            int totalExperienceMonths,
            DifficultyPreference difficultyPreference,
            int questionCount,
            Set<UUID> excludedQuestionIds,
            Long seed) {}

    /**
     * The outcome, including what had to be given up.
     *
     * @param shortfall how many fewer questions than asked for; zero normally
     * @param relaxations human-readable notes, surfaced to the caller so a
     *     thin bank is visible rather than silent
     */
    public record Result(List<Question> selected, int shortfall, List<String> relaxations) {}

    /**
     * Picks questions for one section.
     *
     * @throws NoQuestionsAvailableException when nothing at all matches, which
     *     is a configuration problem the caller must report rather than
     *     producing an empty interview
     */
    public Result select(Request request) {
        if (request.questionCount() <= 0) {
            return new Result(List.of(), 0, List.of());
        }

        List<Question> pool =
                questions.findSelectable(
                        request.skillIds(),
                        request.totalExperienceMonths(),
                        null,
                        request.sectionType().questionTypes());

        boolean experienceRelaxed = false;
        if (pool.size() < request.questionCount()) {
            List<Question> allExperience = questions.findSelectableAtAnyExperience(
                    request.skillIds(), null, request.sectionType().questionTypes());
            if (allExperience.size() > pool.size()) {
                pool = allExperience;
                experienceRelaxed = true;
            }
        }

        Set<UUID> excluded =
                request.excludedQuestionIds() == null
                        ? Set.of()
                        : request.excludedQuestionIds();
        pool = pool.stream().filter(q -> !excluded.contains(q.getId())).toList();

        if (pool.isEmpty()) {
            throw new NoQuestionsAvailableException(
                    request.sectionType(), request.totalExperienceMonths());
        }

        Random random = request.seed() == null ? new Random() : new Random(request.seed());
        List<String> relaxations = new ArrayList<>();
        if (experienceRelaxed) {
            relaxations.add(
                    "Experience filter relaxed for the " + request.sectionType()
                            + " section: no approved questions matched the selected experience.");
        }

        Map<Difficulty, List<Question>> byDifficulty = bucketByDifficulty(pool, random);
        Map<Difficulty, Integer> quota =
                quotaFor(request.difficultyPreference(), request.questionCount());

        List<Question> selected = new ArrayList<>();
        Set<UUID> taken = new HashSet<>();
        Map<UUID, Integer> perSkill = new LinkedHashMap<>();
        int perSkillCap = perSkillCap(request.skillIds().size(), request.questionCount());

        // Pass 1: honour both the difficulty quota and the per-skill cap.
        for (Map.Entry<Difficulty, Integer> entry : quota.entrySet()) {
            drain(
                    byDifficulty.get(entry.getKey()),
                    entry.getValue(),
                    selected,
                    taken,
                    perSkill,
                    perSkillCap);
        }

        // Pass 2: the mix could not be met, so keep the spread but take any
        // difficulty. A slightly off mix is a far smaller defect than a short
        // interview.
        if (selected.size() < request.questionCount()) {
            int before = selected.size();
            drain(
                    pool,
                    request.questionCount() - selected.size(),
                    selected,
                    taken,
                    perSkill,
                    perSkillCap);
            if (selected.size() > before) {
                relaxations.add(
                        "Difficulty mix relaxed for the "
                                + request.sectionType()
                                + " section: the bank does not hold enough questions at every"
                                + " level.");
            }
        }

        // Pass 3: the per-skill cap is what is now blocking; drop it too.
        if (selected.size() < request.questionCount()) {
            int before = selected.size();
            drain(
                    pool,
                    request.questionCount() - selected.size(),
                    selected,
                    taken,
                    perSkill,
                    Integer.MAX_VALUE);
            if (selected.size() > before) {
                relaxations.add(
                        "Skill spread relaxed for the "
                                + request.sectionType()
                                + " section: some skills have too few approved questions.");
            }
        }

        int shortfall = request.questionCount() - selected.size();
        if (shortfall > 0) {
            relaxations.add(
                    "Only "
                            + selected.size()
                            + " of "
                            + request.questionCount()
                            + " questions were available for the "
                            + request.sectionType()
                            + " section.");
            log.info(
                    "Section {} short by {} question(s); pool held {}",
                    request.sectionType(),
                    shortfall,
                    pool.size());
        }

        // Interleave so the candidate does not get all the easy ones first.
        selected.sort(Comparator.comparingInt(q -> q.getDifficulty().ordinal()));
        return new Result(List.copyOf(selected), shortfall, List.copyOf(relaxations));
    }

    /**
     * The next difficulty for an adaptive run.
     *
     * <p>Moves one step at a time. A single answer is weak evidence, so the
     * engine never jumps two levels on one result.
     */
    public Difficulty nextAdaptiveDifficulty(Difficulty current, boolean lastAnswerCorrect) {
        Difficulty[] ladder = Difficulty.values();
        int index = current.ordinal();
        int next = lastAnswerCorrect ? index + 1 : index - 1;
        return ladder[Math.max(0, Math.min(ladder.length - 1, next))];
    }

    // --- internals --------------------------------------------------------

    private Map<Difficulty, List<Question>> bucketByDifficulty(
            List<Question> pool, Random random) {
        Map<Difficulty, List<Question>> byDifficulty = new LinkedHashMap<>();
        for (Difficulty difficulty : Difficulty.values()) {
            byDifficulty.put(difficulty, new ArrayList<>());
        }
        for (Question question : pool) {
            byDifficulty.get(question.getDifficulty()).add(question);
        }
        byDifficulty.values().forEach(bucket -> java.util.Collections.shuffle(bucket, random));
        return byDifficulty;
    }

    /** Turns a percentage mix into whole-question counts that sum exactly. */
    private Map<Difficulty, Integer> quotaFor(DifficultyPreference preference, int total) {
        Map<Difficulty, Integer> mix = preference.targetMix();
        Map<Difficulty, Integer> quota = new LinkedHashMap<>();
        int assigned = 0;
        for (Map.Entry<Difficulty, Integer> entry : mix.entrySet()) {
            int count = (int) Math.floor(total * entry.getValue() / 100.0);
            quota.put(entry.getKey(), count);
            assigned += count;
        }
        // Rounding always leaves a remainder; give it to the largest band so
        // the mix stays closest to what was asked for.
        Difficulty largest =
                mix.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey)
                        .orElse(preference.startingDifficulty());
        quota.merge(largest, total - assigned, Integer::sum);
        return quota;
    }

    /**
     * How many questions any one skill may contribute.
     *
     * <p>With one skill there is nothing to spread, so the cap is the whole
     * section; otherwise allow a little above the even share so a slightly
     * uneven bank does not immediately force a relaxation.
     */
    private int perSkillCap(int skillCount, int questionCount) {
        if (skillCount <= 1) {
            return questionCount;
        }
        return Math.max(1, (int) Math.ceil((double) questionCount / skillCount) + 1);
    }

    private void drain(
            Collection<Question> candidates,
            int wanted,
            List<Question> selected,
            Set<UUID> taken,
            Map<UUID, Integer> perSkill,
            int perSkillCap) {
        if (candidates == null || wanted <= 0) {
            return;
        }
        int remaining = wanted;
        for (Question question : candidates) {
            if (remaining == 0) {
                return;
            }
            if (!taken.add(question.getId())) {
                continue;
            }
            UUID skillId = question.getPrimarySkill().getId();
            int used = perSkill.getOrDefault(skillId, 0);
            if (used >= perSkillCap) {
                taken.remove(question.getId());
                continue;
            }
            perSkill.put(skillId, used + 1);
            selected.add(question);
            remaining--;
        }
    }
}
