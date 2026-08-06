package com.nextapply.admin.service;

import com.nextapply.admin.dto.AdminActionSnippetResponse;
import com.nextapply.admin.dto.AdminApplicationSnippetResponse;
import com.nextapply.admin.dto.AdminChangeUserRoleRequest;
import com.nextapply.admin.dto.AdminPageResponse;
import com.nextapply.admin.dto.AdminUserDetailResponse;
import com.nextapply.admin.dto.AdminUserSummaryResponse;
import com.nextapply.admin.dto.AdminUserUsageStatsResponse;
import com.nextapply.admin.enums.AdminAuditActionType;
import com.nextapply.admin.enums.AdminTargetType;
import com.nextapply.admin.enums.AdminUserSort;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.auth.service.EmailVerificationService;
import com.nextapply.auth.service.RefreshTokenService;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationContactRepository contactRepository;
    private final ApplicationActionRepository actionRepository;
    private final RefreshTokenService refreshTokenService;
    private final EmailVerificationService emailVerificationService;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public AdminPageResponse<AdminUserSummaryResponse> listUsers(
            String query,
            UserRole role,
            Boolean emailVerified,
            Boolean suspended,
            Boolean active,
            AdminUserSort sort,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampPageSize(size), resolveSort(sort));
        Specification<User> specification = Specification.where(hasQuery(query))
                .and(hasRole(role))
                .and(hasEmailVerified(emailVerified))
                .and(hasSuspended(suspended))
                .and(hasActive(active));

        Page<User> usersPage = userRepository.findAll(specification, pageable);
        List<AdminUserSummaryResponse> items = usersPage.getContent().stream()
                .map(user -> AdminUserSummaryResponse.from(
                        user,
                        applicationRepository.countByUser(user),
                        actionRepository.countByApplication_User(user)
                ))
                .toList();

        return AdminPageResponse.from(new PageImpl<>(items, pageable, usersPage.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUserDetail(UUID userId) {
        User user = findUser(userId);
        return buildDetailResponse(user);
    }

    @Transactional
    public AdminUserDetailResponse suspendUser(User adminUser, UUID userId) {
        User user = findUser(userId);
        ensureCanSuspend(adminUser, user);

        if (!user.isSuspended()) {
            user.setSuspended(true);
            user.setSuspendedAt(Instant.now());
            user.setActive(false);
            refreshTokenService.revokeAllActiveForUser(user);
        }

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.USER_SUSPENDED,
                AdminTargetType.USER,
                user.getId(),
                Map.of("email", user.getEmail())
        );

        return buildDetailResponse(user);
    }

    @Transactional
    public AdminUserDetailResponse reactivateUser(User adminUser, UUID userId) {
        User user = findUser(userId);

        user.setSuspended(false);
        user.setSuspendedAt(null);
        user.setActive(true);

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.USER_REACTIVATED,
                AdminTargetType.USER,
                user.getId(),
                Map.of("email", user.getEmail())
        );

        return buildDetailResponse(user);
    }

    @Transactional
    public AdminUserDetailResponse changeUserRole(User adminUser, UUID userId, AdminChangeUserRoleRequest request) {
        User user = findUser(userId);
        UserRole previousRole = user.getRole();
        UserRole nextRole = request.role();

        if (previousRole == nextRole) {
            return buildDetailResponse(user);
        }

        ensureCanChangeRole(adminUser, user, nextRole);
        user.setRole(nextRole);

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.USER_ROLE_CHANGED,
                AdminTargetType.USER,
                user.getId(),
                Map.of("email", user.getEmail(), "fromRole", previousRole.name(), "toRole", nextRole.name())
        );

        return buildDetailResponse(user);
    }

    @Transactional
    public AuthOperationResponse resendVerification(User adminUser, UUID userId) {
        User user = findUser(userId);
        AuthOperationResponse response = emailVerificationService.resendVerificationEmail(user);

        adminAuditService.log(
                adminUser,
                AdminAuditActionType.USER_VERIFICATION_RESEND,
                AdminTargetType.USER,
                user.getId(),
                Map.of("email", user.getEmail(), "message", response.message())
        );

        return response;
    }

    private AdminUserDetailResponse buildDetailResponse(User user) {
        long applicationCount = applicationRepository.countByUser(user);
        long contactCount = contactRepository.countByApplication_User(user);
        long actionCount = actionRepository.countByApplication_User(user);
        long pendingActionCount = actionRepository.countByApplication_UserAndStatus(user, ApplicationActionStatus.PENDING);
        long doneActionCount = actionRepository.countByApplication_UserAndStatus(user, ApplicationActionStatus.DONE);
        long skippedActionCount = actionRepository.countByApplication_UserAndStatus(user, ApplicationActionStatus.SKIPPED);
        long canceledActionCount = actionRepository.countByApplication_UserAndStatus(user, ApplicationActionStatus.CANCELED);

        AdminUserUsageStatsResponse usage = new AdminUserUsageStatsResponse(
                applicationCount,
                contactCount,
                actionCount,
                pendingActionCount,
                doneActionCount,
                skippedActionCount,
                canceledActionCount
        );

        List<AdminApplicationSnippetResponse> recentApplications = applicationRepository
                .findTop5ByUserOrderByUpdatedAtDescCreatedAtDesc(user)
                .stream()
                .map(AdminApplicationSnippetResponse::from)
                .toList();
        List<AdminActionSnippetResponse> recentActions = actionRepository
                .findTop10ByApplication_UserOrderByUpdatedAtDescCreatedAtDesc(user)
                .stream()
                .map(AdminActionSnippetResponse::from)
                .toList();

        return AdminUserDetailResponse.from(user, usage, recentApplications, recentActions);
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void ensureCanSuspend(User adminUser, User targetUser) {
        if (adminUser.getId().equals(targetUser.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot suspend your own account");
        }

        if (targetUser.getRole() == UserRole.SUPER_ADMIN
                && userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN) <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot suspend the last active SUPER_ADMIN account"
            );
        }
    }

    private void ensureCanChangeRole(User adminUser, User targetUser, UserRole nextRole) {
        if (targetUser.getRole() != UserRole.SUPER_ADMIN || nextRole == UserRole.SUPER_ADMIN) {
            return;
        }

        if (adminUser.getId().equals(targetUser.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot remove your own SUPER_ADMIN role");
        }

        if (userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN) <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot demote the last active SUPER_ADMIN account"
            );
        }
    }

    private Specification<User> hasQuery(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }

        String normalizedQuery = "%" + query.trim().toLowerCase() + "%";
        return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.or(
                criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), normalizedQuery),
                criteriaBuilder.like(criteriaBuilder.lower(root.get("firstName")), normalizedQuery),
                criteriaBuilder.like(criteriaBuilder.lower(root.get("lastName")), normalizedQuery)
        );
    }

    private Specification<User> hasRole(UserRole role) {
        if (role == null) {
            return null;
        }
        return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.equal(root.get("role"), role);
    }

    private Specification<User> hasEmailVerified(Boolean emailVerified) {
        if (emailVerified == null) {
            return null;
        }
        return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.equal(root.get("emailVerified"), emailVerified);
    }

    private Specification<User> hasSuspended(Boolean suspended) {
        if (suspended == null) {
            return null;
        }
        return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.equal(root.get("suspended"), suspended);
    }

    private Specification<User> hasActive(Boolean active) {
        if (active == null) {
            return null;
        }
        return (root, criteriaQuery, criteriaBuilder) -> criteriaBuilder.equal(root.get("active"), active);
    }

    private Sort resolveSort(AdminUserSort sort) {
        AdminUserSort resolvedSort = sort == null ? AdminUserSort.CREATED_AT_DESC : sort;
        return switch (resolvedSort) {
            case CREATED_AT_DESC -> Sort.by(Sort.Order.desc("createdAt"));
            case LAST_LOGIN_DESC -> Sort.by(Sort.Order.desc("lastLoginAt"), Sort.Order.desc("createdAt"));
            case LAST_SEEN_DESC -> Sort.by(Sort.Order.desc("lastSeenAt"), Sort.Order.desc("createdAt"));
            case EMAIL_ASC -> Sort.by(Sort.Order.asc("email"));
        };
    }

    private int clampPageSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }
}
