package com.nextroundprep.question.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Normalises question text and derives the duplicate-detection hash.
 *
 * <p>The spec forbids inflating the bank with reworded copies, so "the same
 * question with different punctuation" has to collide. Normalisation
 * therefore strips everything that does not change what is being asked:
 * accents, case, punctuation and whitespace runs. It deliberately does
 * <em>not</em> stem words or drop stop words — "when should you not use an
 * index" and "when should you use an index" must stay distinct.
 */
@Component
public class QuestionContentHasher {

    /** Collapses the text to its comparable form. */
    public String normalize(String questionText) {
        if (questionText == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(questionText, Normalizer.Form.NFKD);
        StringBuilder builder = new StringBuilder(decomposed.length());
        boolean lastWasSpace = true;
        for (int index = 0; index < decomposed.length(); index++) {
            char character = decomposed.charAt(index);
            if (Character.getType(character) == Character.NON_SPACING_MARK) {
                continue;
            }
            if (Character.isLetterOrDigit(character)) {
                builder.append(Character.toLowerCase(character));
                lastWasSpace = false;
            } else if (!lastWasSpace) {
                builder.append(' ');
                lastWasSpace = true;
            }
        }
        return builder.toString().trim();
    }

    /**
     * SHA-256 over the skill and the normalised text.
     *
     * <p>Scoped by skill because the same wording can be a legitimately
     * different question under a different technology — "how do you handle
     * nulls" means one thing for SQL and another for Java.
     */
    public String hash(UUID primarySkillId, String questionText) {
        String payload = primarySkillId + "\u0000" + normalize(questionText);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandated by the JDK specification; its absence is not
            // a condition any caller could sensibly recover from.
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
