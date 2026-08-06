package com.nextapply.admin.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record AdminPageResponse<T>(
        List<T> items,
        long totalElements,
        int totalPages,
        int page,
        int size
) {

    public static <T> AdminPageResponse<T> from(Page<T> page) {
        return new AdminPageResponse<>(
                page.getContent(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumber(),
                page.getSize()
        );
    }
}
