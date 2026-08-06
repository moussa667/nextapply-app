package com.nextapply.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.admin.dto.AdminEmailSendResponse;
import com.nextapply.admin.dto.AdminSendEmailToSegmentRequest;
import com.nextapply.admin.enums.AdminEmailTargetType;
import com.nextapply.admin.repository.AdminEmailLogRepository;
import com.nextapply.shared.mail.TransactionalEmailService;
import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminEmailServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AdminEmailLogRepository adminEmailLogRepository;

    @Mock
    private TransactionalEmailService transactionalEmailService;

    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private AdminEmailService adminEmailService;

    @Test
    void sendToSegmentEmailsAllResolvedUsersAndReturnsCounts() {
        User adminUser = buildUser("admin@example.com", UserRole.SUPER_ADMIN);
        User firstUser = buildUser("first@example.com", UserRole.USER);
        User secondUser = buildUser("second@example.com", UserRole.USER);

        when(userRepository.findAllByActiveTrueAndSuspendedFalseOrderByCreatedAtDesc())
                .thenReturn(List.of(firstUser, secondUser));
        when(adminEmailLogRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AdminEmailSendResponse response = adminEmailService.sendToSegment(
                adminUser,
                new AdminSendEmailToSegmentRequest(
                        AdminEmailTargetType.ACTIVE_USERS,
                        "Sujet admin",
                        "Contenu admin"
                )
        );

        assertEquals(AdminEmailTargetType.ACTIVE_USERS, response.targetType());
        assertEquals(2, response.targetedUsers());
        assertEquals(2, response.sentCount());
        assertEquals(0, response.failedCount());
        verify(transactionalEmailService).sendPlainText("first@example.com", "Sujet admin", "Contenu admin");
        verify(transactionalEmailService).sendPlainText("second@example.com", "Sujet admin", "Contenu admin");
        verify(adminAuditService).log(any(), any(), any(), any(), any());
    }

    private User buildUser(String email, UserRole role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setRole(role);
        user.setActive(true);
        user.setSuspended(false);
        return user;
    }
}
