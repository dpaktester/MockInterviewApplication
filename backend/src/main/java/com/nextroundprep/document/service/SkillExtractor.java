package com.nextroundprep.document.service;

import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillAlias;
import com.nextroundprep.catalog.repository.SkillRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds catalogue skills mentioned in a résumé or job description.
 *
 * <p>Deliberately a dictionary match against the skill catalogue and its
 * aliases rather than anything cleverer. The output is a <em>proposal the
 * candidate confirms</em>, so precision matters far more than recall: a
 * missed skill costs one checkbox, whereas a confidently wrong one that
 * nobody notices sends the candidate into an interview on a technology they
 * do not claim.
 *
 * <p>Matching is therefore whole-word and case-insensitive, and never a
 * substring: "Java" must not match "JavaScript", and "R" must not match every
 * capital R on the page. Short names are only matched when they appear as a
 * standalone token, which is why the word boundaries are applied even to
 * aliases like "JS" and "Go".
 *
 * <p>Confidence is a transparent heuristic, not a probability: a hit on the
 * canonical name counts for more than a hit on an alias, and repeated
 * mentions raise it a little. It is shown to the candidate purely as ordering.
 */
@Component
public class SkillExtractor {

    private static final BigDecimal NAME_MATCH = new BigDecimal("0.800");
    private static final BigDecimal ALIAS_MATCH = new BigDecimal("0.600");
    private static final BigDecimal REPEAT_BONUS = new BigDecimal("0.050");
    private static final BigDecimal MAX_CONFIDENCE = new BigDecimal("0.990");

    /** Beyond this, extra proposals are noise the candidate has to wade through. */
    static final int MAX_PROPOSALS = 30;

    private final SkillRepository skills;

    public SkillExtractor(SkillRepository skills) {
        this.skills = skills;
    }

    /** One matched skill with the evidence that produced it. */
    public record Match(Skill skill, String rawLabel, BigDecimal confidence, String evidence) {}

    @Transactional(readOnly = true)
    public List<Match> extract(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String haystack = text.toLowerCase(Locale.ROOT);
        Map<Skill, Match> best = new LinkedHashMap<>();

        for (Skill skill : skills.findAllActiveWithAliases()) {
            Occurrence byName = find(haystack, text, skill.getName());
            if (byName != null) {
                record(best, skill, skill.getName(), NAME_MATCH, byName);
                continue;
            }
            for (SkillAlias alias : skill.getAliases()) {
                Occurrence byAlias = find(haystack, text, alias.getAlias());
                if (byAlias != null) {
                    record(best, skill, alias.getAlias(), ALIAS_MATCH, byAlias);
                    break;
                }
            }
        }

        List<Match> matches = new ArrayList<>(best.values());
        matches.sort(
                Comparator.comparing(Match::confidence)
                        .reversed()
                        .thenComparing(match -> match.skill().getName()));
        return matches.size() > MAX_PROPOSALS ? matches.subList(0, MAX_PROPOSALS) : matches;
    }

    private void record(
            Map<Skill, Match> best,
            Skill skill,
            String label,
            BigDecimal base,
            Occurrence occurrence) {
        BigDecimal confidence =
                base.add(REPEAT_BONUS.multiply(BigDecimal.valueOf(Math.min(occurrence.count - 1, 3))))
                        .min(MAX_CONFIDENCE);
        best.put(skill, new Match(skill, label, confidence, occurrence.evidence));
    }

    private record Occurrence(int count, String evidence) {}

    /**
     * Whole-word, case-insensitive search returning the hit count and a
     * snippet of surrounding text as evidence.
     */
    private Occurrence find(String haystack, String original, String term) {
        if (term == null || term.isBlank()) {
            return null;
        }
        Pattern pattern =
                Pattern.compile(
                        "(?<![\\p{L}\\p{N}+#.])"
                                + Pattern.quote(term.toLowerCase(Locale.ROOT))
                                + "(?![\\p{L}\\p{N}+#])");
        Matcher matcher = pattern.matcher(haystack);
        int count = 0;
        String evidence = null;
        while (matcher.find()) {
            count++;
            if (evidence == null) {
                evidence = snippet(original, matcher.start(), matcher.end());
            }
        }
        return count == 0 ? null : new Occurrence(count, evidence);
    }

    /** About a line of context around the hit, so the candidate can judge it. */
    private String snippet(String text, int start, int end) {
        int from = Math.max(0, start - 60);
        int to = Math.min(text.length(), end + 60);
        String fragment = text.substring(from, to).replace('\n', ' ').trim();
        return (from > 0 ? "…" : "") + fragment + (to < text.length() ? "…" : "");
    }
}
