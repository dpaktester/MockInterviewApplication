package com.nextroundprep.common.dto;

import com.nextroundprep.common.exception.ValidationException;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Builds a safe {@link Pageable} from untrusted query parameters.
 *
 * <p>Two protections that Spring's {@code PageableHandlerMethodArgumentResolver}
 * does not give for free:
 *
 * <ul>
 *   <li><b>A hard size ceiling.</b> {@code ?size=1000000} on a large table is a
 *       cheap denial-of-service, so sizes are clamped to {@value #MAX_PAGE_SIZE}.
 *   <li><b>A sort allow-list.</b> Sort properties become part of the generated
 *       SQL and can be used to traverse associations ({@code
 *       sort=user.passwordHash}), which both leaks the shape of the model and
 *       lets a caller order rows by a secret to read it one bit at a time.
 *       Every endpoint therefore declares exactly which fields are sortable.
 * </ul>
 */
public final class PageableFactory {

    public static final int MAX_PAGE_SIZE = 100;
    public static final int DEFAULT_PAGE_SIZE = 20;

    private PageableFactory() {}

    /**
     * @param page zero-based page index; negatives are treated as 0
     * @param size clamped to 1..{@value #MAX_PAGE_SIZE}
     * @param sort {@code field,asc|desc} tokens, or {@code null}
     * @param sortableFields the properties this endpoint permits sorting on
     * @param defaultSort applied when the caller supplies no usable sort
     */
    public static Pageable of(
            Integer page, Integer size, String[] sort, Set<String> sortableFields, Sort defaultSort) {

        int pageIndex = page == null || page < 0 ? 0 : page;
        int pageSize = size == null || size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);

        Sort resolved = parseSort(sort, sortableFields);
        return PageRequest.of(pageIndex, pageSize, resolved.isSorted() ? resolved : defaultSort);
    }

    private static Sort parseSort(String[] sort, Set<String> sortableFields) {
        if (sort == null || sort.length == 0) {
            return Sort.unsorted();
        }
        Sort resolved = Sort.unsorted();
        for (String token : sort) {
            if (token == null || token.isBlank()) {
                continue;
            }
            String[] parts = token.split(",", 2);
            String property = parts[0].trim();
            if (!sortableFields.contains(property)) {
                // Rejected loudly rather than ignored: silently returning a
                // differently-ordered page is a subtle source of paging bugs.
                throw ValidationException.field(
                        "sort", "must be one of " + String.join(", ", sortableFields.stream().sorted().toList()));
            }
            Sort.Direction direction =
                    parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim())
                            ? Sort.Direction.DESC
                            : Sort.Direction.ASC;
            resolved = resolved.and(Sort.by(direction, property));
        }
        return resolved;
    }
}
