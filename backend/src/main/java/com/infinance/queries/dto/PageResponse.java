package com.infinance.queries.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable JSON envelope for paginated results.
 * <p>
 * Spring Data's {@code PageImpl} serialises to an unstable, internally
 * documented JSON shape that can change between versions; returning it
 * directly produces a runtime warning and couples clients to Spring
 * internals. This record provides a fixed, documented schema instead.
 *
 * @param content       items on this page
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements total number of matching records across all pages
 * @param totalPages    number of pages at the current page size
 * @param first         {@code true} if this is the first page
 * @param last          {@code true} if this is the last page
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    /** Build a {@code PageResponse} from any Spring Data {@link Page}. */
    public static <T> PageResponse<T> of(Page<T> source) {
        return new PageResponse<>(
                source.getContent(),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages(),
                source.isFirst(),
                source.isLast()
        );
    }
}
