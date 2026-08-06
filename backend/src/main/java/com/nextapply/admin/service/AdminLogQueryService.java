package com.nextapply.admin.service;

import com.nextapply.admin.dto.AdminAuditLogResponse;
import com.nextapply.admin.dto.AdminPageResponse;
import com.nextapply.admin.repository.AdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminLogQueryService {

    private final AdminAuditLogRepository adminAuditLogRepository;

    @Transactional(readOnly = true)
    public AdminPageResponse<AdminAuditLogResponse> getAuditLogs(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), clampPageSize(size));
        Page<AdminAuditLogResponse> logs = adminAuditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(AdminAuditLogResponse::from);
        return AdminPageResponse.from(new PageImpl<>(logs.getContent(), pageable, logs.getTotalElements()));
    }

    private int clampPageSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }
}
