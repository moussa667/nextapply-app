package com.nextapply.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextapply.admin.entity.AdminAuditLog;
import com.nextapply.admin.enums.AdminAuditActionType;
import com.nextapply.admin.enums.AdminTargetType;
import com.nextapply.admin.repository.AdminAuditLogRepository;
import com.nextapply.users.entity.User;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminAuditLogRepository adminAuditLogRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void log(
            User adminUser,
            AdminAuditActionType actionType,
            AdminTargetType targetType,
            UUID targetId,
            Map<String, Object> metadata
    ) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminUser(adminUser);
        log.setActionType(actionType);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setMetadataJson(toJson(metadata));
        adminAuditLogRepository.save(log);
    }

    private String toJson(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize admin audit metadata", exception);
        }
    }
}
