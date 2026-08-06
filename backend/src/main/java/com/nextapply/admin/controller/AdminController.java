package com.nextapply.admin.controller;

import com.nextapply.admin.dto.AdminChangeUserRoleRequest;
import com.nextapply.admin.dto.AdminDashboardActivityResponse;
import com.nextapply.admin.dto.AdminDashboardSummaryResponse;
import com.nextapply.admin.dto.AdminEmailLogResponse;
import com.nextapply.admin.dto.AdminEmailSendResponse;
import com.nextapply.admin.dto.AdminPageResponse;
import com.nextapply.admin.dto.AdminSendEmailToSegmentRequest;
import com.nextapply.admin.dto.AdminSendEmailToUserRequest;
import com.nextapply.admin.dto.AdminAuditLogResponse;
import com.nextapply.admin.dto.AdminUserDetailResponse;
import com.nextapply.admin.dto.AdminUserSummaryResponse;
import com.nextapply.admin.enums.AdminUserSort;
import com.nextapply.admin.service.AdminDashboardService;
import com.nextapply.admin.service.AdminEmailService;
import com.nextapply.admin.service.AdminLogQueryService;
import com.nextapply.admin.service.AdminUserService;
import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminDashboardService adminDashboardService;
    private final AdminUserService adminUserService;
    private final AdminEmailService adminEmailService;
    private final AdminLogQueryService adminLogQueryService;

    @GetMapping("/dashboard/summary")
    public AdminDashboardSummaryResponse getDashboardSummary() {
        return adminDashboardService.getSummary();
    }

    @GetMapping("/dashboard/activity")
    public AdminDashboardActivityResponse getDashboardActivity(
            @RequestParam(defaultValue = "14") int days
    ) {
        return adminDashboardService.getActivity(days);
    }

    @GetMapping("/users")
    public AdminPageResponse<AdminUserSummaryResponse> listUsers(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Boolean emailVerified,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) AdminUserSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return adminUserService.listUsers(query, role, emailVerified, suspended, active, sort, page, size);
    }

    @GetMapping("/users/{id}")
    public AdminUserDetailResponse getUserDetail(@PathVariable UUID id) {
        return adminUserService.getUserDetail(id);
    }

    @PatchMapping("/users/{id}/suspend")
    public AdminUserDetailResponse suspendUser(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return adminUserService.suspendUser(currentUser, id);
    }

    @PatchMapping("/users/{id}/reactivate")
    public AdminUserDetailResponse reactivateUser(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return adminUserService.reactivateUser(currentUser, id);
    }

    @PatchMapping("/users/{id}/role")
    public AdminUserDetailResponse changeUserRole(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody AdminChangeUserRoleRequest request
    ) {
        return adminUserService.changeUserRole(currentUser, id, request);
    }

    @PostMapping("/users/{id}/resend-verification")
    public AuthOperationResponse resendVerification(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return adminUserService.resendVerification(currentUser, id);
    }

    @PostMapping("/emails/send-to-user")
    public AdminEmailSendResponse sendToUser(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody AdminSendEmailToUserRequest request
    ) {
        return adminEmailService.sendToUser(currentUser, request);
    }

    @PostMapping("/emails/send-to-segment")
    public AdminEmailSendResponse sendToSegment(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody AdminSendEmailToSegmentRequest request
    ) {
        return adminEmailService.sendToSegment(currentUser, request);
    }

    @GetMapping("/emails/logs")
    public AdminPageResponse<AdminEmailLogResponse> getEmailLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return adminEmailService.getLogs(page, size);
    }

    @GetMapping("/audit-logs")
    public AdminPageResponse<AdminAuditLogResponse> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return adminLogQueryService.getAuditLogs(page, size);
    }
}
