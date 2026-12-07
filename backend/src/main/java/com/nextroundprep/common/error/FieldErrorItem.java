package com.nextroundprep.common.error;

/**
 * One field-level validation failure.
 *
 * @param field the offending property, in dotted path form for nested objects (for example {@code
 *     options[2].text})
 * @param message why the value was rejected
 */
public record FieldErrorItem(String field, String message) {}
