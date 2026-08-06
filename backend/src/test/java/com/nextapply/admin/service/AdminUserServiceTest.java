package com.nextapply.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.admin.dto.AdminChangeUserRoleRequest;
import com.nextapply.admin.dto.AdminUserDetailResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.auth.service.EmailVerificationService;
import com.nextapply.auth.service.RefreshTokenService;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationContactRepository contactRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private EmailVerificationService emailVerificationService;

    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private AdminUserService adminUserService;

    @Test
    void suspendUserRevokesSessionsAndMarksAccountSuspended() {
        User adminUser = buildUser(UserRole.SUPER_ADMIN, "admin@example.com");
        User targetUser = buildUser(UserRole.USER, "user@example.com");
        Application application = buildApplication(targetUser);
        ApplicationAction action = buildAction(application);

        when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));
        when(applicationRepository.countByUser(targetUser)).thenReturn(1L);
        when(contactRepository.countByApplication_User(targetUser)).thenReturn(0L);
        when(actionRepository.countByApplication_User(targetUser)).thenReturn(1L);
        when(actionRepository.countByApplication_UserAndStatus(targetUser, ApplicationActionStatus.PENDING)).thenReturn(1L);
        when(actionRepository.countByApplication_UserAndStatus(targetUser, ApplicationActionStatus.DONE)).thenReturn(0L);
        when(actionRepository.countByApplication_UserAndStatus(targetUser, ApplicationActionStatus.SKIPPED)).thenReturn(0L);
        when(actionRepository.countByApplication_UserAndStatus(targetUser, ApplicationActionStatus.CANCELED)).thenReturn(0L);
        when(applicationRepository.findTop5ByUserOrderByUpdatedAtDescCreatedAtDesc(targetUser)).thenReturn(List.of(application));
        when(actionRepository.findTop10ByApplication_UserOrderByUpdatedAtDescCreatedAtDesc(targetUser)).thenReturn(List.of(action));

        AdminUserDetailResponse response = adminUserService.suspendUser(adminUser, targetUser.getId());

        assertTrue(targetUser.isSuspended());
        assertFalse(targetUser.isActive());
        assertTrue(targetUser.getSuspendedAt() != null);
        assertEquals(targetUser.getId(), response.id());
        verify(refreshTokenService).revokeAllActiveForUser(targetUser);
        verify(adminAuditService).log(any(), any(), any(), any(), any());
    }

    @Test
    void suspendUserRejectsSelfSuspension() {
        User adminUser = buildUser(UserRole.SUPER_ADMIN, "admin@example.com");

        when(userRepository.findById(adminUser.getId())).thenReturn(Optional.of(adminUser));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminUserService.suspendUser(adminUser, adminUser.getId())
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(refreshTokenService, never()).revokeAllActiveForUser(adminUser);
    }

    @Test
    void changeUserRoleRejectsDemotingLastActiveSuperAdmin() {
        User adminUser = buildUser(UserRole.SUPER_ADMIN, "owner@example.com");
        User targetUser = buildUser(UserRole.SUPER_ADMIN, "other-admin@example.com");

        when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));
        when(userRepository.countByRoleAndActiveTrueAndSuspendedFalse(UserRole.SUPER_ADMIN)).thenReturn(1L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminUserService.changeUserRole(
                        adminUser,
                        targetUser.getId(),
                        new AdminChangeUserRoleRequest(UserRole.USER)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    private User buildUser(UserRole role, String email) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(role);
        user.setEmail(email);
        user.setFirstName("Demo");
        user.setLastName("User");
        user.setActive(true);
        user.setSuspended(false);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
    }

    private Application buildApplication(User user) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Backend Engineer");
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setApplicationDate(LocalDate.now());
        application.setUpdatedAt(Instant.now());
        return application;
    }

    private ApplicationAction buildAction(Application application) {
        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(LocalDate.now());
        action.setUpdatedAt(Instant.now());
        return action;
    }
}
