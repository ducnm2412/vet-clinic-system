package com.vetclinic.auth.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

// Kết quả phân trang, cùng cấu trúc với các service khác để frontend dùng chung
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages, boolean last) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isLast());
    }
}
