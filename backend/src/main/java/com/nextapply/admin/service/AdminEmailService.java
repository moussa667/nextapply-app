package com.nextapply.admin.service;

import com.nextapply.admin.dto.AdminEmailSendResponse;
import com.nextapply.admin.dto.AdminPageResponse;
import com.nextapply.admin.dto.AdminSendEmailToSegmentRequest;
import com.nextapply.admin.dto.AdminSendEmailToUserRequest;
import com.nextapply.admin.dto.AdminEmailLogResponse;
import com.nextapply.admin.entity.AdminEmailLog;
import com.nextapply.admin.enums.AdminAuditActionType;
import com.nextapply.admin.enums.AdminEmailLogStatus;
import com.nextapply.admin.enums.AdminEmailTargetType;
import com.nextapply.admin.enums.AdminTargetType;
import com.nextapply.admin.repository.AdminEmailLogRepository;
import com.nextapply.shared.mail.TransactionalEmailService;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminEmailService {

    private final UserRepository userRepository;
    private final AdminEmailLogRepository adminEmailLogRepository;
    private final TransactionalEmailService transactionalEmailService;
    private final AdminAuditService adminAuditService;

    @Transactional
    public AdminEmailSendResponse sendToUser(User adminUser, AdminSendEmailToUserRequest request) {
        User targetUser = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target user not found"));

        AdminEmailLog log = sendSingleEmail(
                adminUser,
                targetUser,
                AdminEmailTargetType.USER,
                null,
                request.subject(),
                request.body()
        );

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.ADMIN_EMAIL_SENT_TO_USER,
                AdminTargetType.USER,
                targetUser.getId(),
                Map.of("recipientEmail", targetUser.getEmail(), "status", log.getStatus().name())
        );

        int sentCount = log.getStatus() == AdminEmailLogStatus.SENT ? 1 : 0;
        return new AdminEmailSendResponse(AdminEmailTargetType.USER, 1, sentCount, 1 - sentCount);
    }

    @Transactional
    public AdminEmailSendResponse sendToSegment(User adminUser, AdminSendEmailToSegmentRequest request) {
        AdminEmailTargetType targetType = request.targetType();
        if (targetType == AdminEmailTargetType.USER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "USER is not a valid segment target type");
        }

        List<User> targetUsers = resolveSegmentUsers(targetType);
        Set<UUID> uniqueUserIds = new LinkedHashSet<>();
        int sentCount = 0;
        int failedCount = 0;

        for (User targetUser : targetUsers) {
            if (!uniqueUserIds.add(targetUser.getId())) {
                continue;
            }

            AdminEmailLog log = sendSingleEmail(
                    adminUser,
                    targetUser,
                    targetType,
                    targetType.name(),
                    request.subject(),
                    request.body()
            );

            if (log.getStatus() == AdminEmailLogStatus.SENT) {
                sentCount++;
            } else {
                failedCount++;
            }
        }

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.ADMIN_EMAIL_SENT_TO_SEGMENT,
                AdminTargetType.EMAIL_SEGMENT,
                null,
                Map.of(
                        "segment", targetType.name(),
                        "targetedUsers", uniqueUserIds.size(),
                        "sentCount", sentCount,
                        "failedCount", failedCount
                )
        );

        return new AdminEmailSendResponse(targetType, uniqueUserIds.size(), sentCount, failedCount);
    }

    @Transactional(readOnly = true)
    public AdminPageResponse<AdminEmailLogResponse> getLogs(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), clampPageSize(size));
        Page<AdminEmailLog> logs = adminEmailLogRepository.findAllByOrderBySentAtDesc(pageable);
        List<AdminEmailLogResponse> items = logs.getContent().stream().map(AdminEmailLogResponse::from).toList();
        return AdminPageResponse.from(new PageImpl<>(items, pageable, logs.getTotalElements()));
    }

    private List<User> resolveSegmentUsers(AdminEmailTargetType targetType) {
        return switch (targetType) {
            case ALL_USERS -> userRepository.findAllByOrderByCreatedAtDesc();
            case ACTIVE_USERS -> userRepository.findAllByActiveTrueAndSuspendedFalseOrderByCreatedAtDesc();
            case UNVERIFIED_USERS -> userRepository.findAllByEmailVerifiedFalseOrderByCreatedAtDesc();
            case USER -> List.of();
        };
    }

    private AdminEmailLog sendSingleEmail(
            User adminUser,
            User targetUser,
            AdminEmailTargetType targetType,
            String segmentName,
            String subject,
            String body
    ) {
        AdminEmailLog log = new AdminEmailLog();
        log.setSentByUser(adminUser);
        log.setTargetType(targetType);
        log.setTargetUser(targetUser);
        log.setRecipientEmail(targetUser.getEmail());
        log.setSegmentName(segmentName);
        log.setSubject(subject.trim());
        log.setBody(body.trim());

        try {
            transactionalEmailService.sendPlainText(targetUser.getEmail(), subject, body);
            log.setStatus(AdminEmailLogStatus.SENT);
            log.setFailureReason(null);
        } catch (RuntimeException exception) {
            log.setStatus(AdminEmailLogStatus.FAILED);
            log.setFailureReason(trimToNull(exception.getMessage()));
        }

        return adminEmailLogRepository.save(log);
    }

    private int clampPageSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
