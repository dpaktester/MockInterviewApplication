package com.nextroundprep.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nextroundprep.common.dto.PageableFactory;
import com.nextroundprep.common.exception.ValidationException;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

class PageableFactoryTest {

    private static final Set<String> ALLOWED = Set.of("createdAt", "name");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    @Test
    @DisplayName("missing parameters fall back to the documented defaults")
    void defaultsApply() {
        Pageable pageable = PageableFactory.of(null, null, null, ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(PageableFactory.DEFAULT_PAGE_SIZE);
        assertThat(pageable.getSort()).isEqualTo(DEFAULT_SORT);
    }

    @Test
    @DisplayName("an oversized page is clamped instead of becoming a cheap denial of service")
    void sizeIsClamped() {
        assertThat(PageableFactory.of(0, 1_000_000, null, ALLOWED, DEFAULT_SORT).getPageSize())
                .isEqualTo(PageableFactory.MAX_PAGE_SIZE);
    }

    @Test
    @DisplayName("negative or zero inputs are normalised rather than rejected")
    void negativeInputsAreNormalised() {
        Pageable pageable = PageableFactory.of(-5, 0, null, ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(PageableFactory.DEFAULT_PAGE_SIZE);
    }

    @Test
    @DisplayName("an allow-listed sort is honoured, including its direction")
    void allowedSortIsApplied() {
        Pageable pageable = PageableFactory.of(0, 10, new String[] {"name,desc"}, ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getSort().getOrderFor("name")).isNotNull();
        assertThat(pageable.getSort().getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("a property outside the allow-list is rejected, not silently ignored")
    void disallowedSortIsRejected() {
        assertThatThrownBy(
                        () ->
                                PageableFactory.of(
                                        0, 10, new String[] {"passwordHash"}, ALLOWED, DEFAULT_SORT))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("association traversal through the sort parameter is rejected")
    void associationTraversalIsRejected() {
        assertThatThrownBy(
                        () ->
                                PageableFactory.of(
                                        0, 10, new String[] {"user.passwordHash"}, ALLOWED, DEFAULT_SORT))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("blank sort tokens are skipped and leave the default in place")
    void blankTokensAreSkipped() {
        Pageable pageable = PageableFactory.of(0, 10, new String[] {"", "  "}, ALLOWED, DEFAULT_SORT);

        assertThat(pageable.getSort()).isEqualTo(DEFAULT_SORT);
    }
}
