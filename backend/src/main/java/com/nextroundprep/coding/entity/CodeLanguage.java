package com.nextroundprep.coding.entity;

import java.util.Locale;
import java.util.Optional;

/**
 * Languages the platform knows how to describe.
 *
 * <p>Membership here is <em>not</em> permission to execute. A submission is
 * only ever dispatched when the language is also enabled on the challenge and
 * present in {@code nrp.runner.allowed-languages}. The values mirror the
 * {@code ck_challenge_language} check constraint in {@code V5}.
 */
public enum CodeLanguage {
    JAVA("Java", "java"),
    PYTHON("Python", "py"),
    JAVASCRIPT("JavaScript", "js"),
    TYPESCRIPT("TypeScript", "ts"),
    CSHARP("C#", "cs"),
    CPP("C++", "cpp"),
    C("C", "c"),
    GO("Go", "go"),
    KOTLIN("Kotlin", "kt"),
    RUBY("Ruby", "rb"),
    PHP("PHP", "php"),
    SQL("SQL", "sql"),
    BASH("Bash", "sh");

    private final String displayName;
    private final String fileExtension;

    CodeLanguage(String displayName, String fileExtension) {
        this.displayName = displayName;
        this.fileExtension = fileExtension;
    }

    public String displayName() {
        return displayName;
    }

    public String fileExtension() {
        return fileExtension;
    }

    /** Lenient lookup used for import and configuration parsing. */
    public static Optional<CodeLanguage> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        normalized =
                switch (normalized) {
                    case "C#", "C_SHARP" -> "CSHARP";
                    case "C++", "C_PLUS_PLUS" -> "CPP";
                    case "NODE", "NODEJS", "NODE_JS" -> "JAVASCRIPT";
                    case "PY", "PYTHON3" -> "PYTHON";
                    default -> normalized;
                };
        for (CodeLanguage language : values()) {
            if (language.name().equals(normalized)) {
                return Optional.of(language);
            }
        }
        return Optional.empty();
    }
}
