package com.nextroundprep.common.dto;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * The list-response envelope used by every paginated endpoint.
 *
 * <p>Spring's own {@code PageImpl} is deliberately not serialised directly: its
 * JSON shape is an unstable implementation detail (it changed across Boot
 * versions and emits a large nested {@code pageable} block), and it would leak
 * entity objects if a caller forgot to map. This record is the documented
 * contract in {@code docs/api-documentation.md}.
 *
 * @param content the page of already-mapped DTOs
 * @param page zero-based page index
 * @param size requested page size
 * @param totalElements total matching rows across all pages
 * @param totalPages total number of pages
 * @param first whether this is the first page
 * @param last whether this is the last page
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    /** Wraps an already-mapped {@link Page}. */
    public static <T> PageResponse<T> from(Page<T> source) {
        return new PageResponse<>(
                List.copyOf(source.getContent()),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages(),
                source.isFirst(),
                source.isLast());
    }

    /**
     * Maps an entity page to a DTO page in one step.
     *
     * <p>Provided so controllers never have the option of returning a page of
     * entities, which is how answer keys and password hashes escape.
     */
    public static <E, T> PageResponse<T> from(Page<E> source, Function<E, T> mapper) {
        return new PageResponse<>(
                source.getContent().stream().map(mapper).toList(),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages(),
                source.isFirst(),
                source.isLast());
    }

    /** An empty page, used when a filter is unsatisfiable without hitting the database. */
    public static <T> PageResponse<T> empty(int page, int size) {
        return new PageResponse<>(List.of(), page, size, 0L, 0, true, true);
    }
}
