package com.nextapply.users.service;

import com.nextapply.admin.repository.AdminAuditLogRepository;
import com.nextapply.admin.repository.AdminEmailLogRepository;
import com.nextapply.applications.repository.ActionReminderRepository;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationSkillAnalysisRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.auth.repository.EmailVerificationTokenRepository;
import com.nextapply.auth.repository.PasswordResetTokenRepository;
import com.nextapply.auth.repository.RefreshTokenRepository;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvSkillRepository;
import com.nextapply.profile.service.storage.CvStorageService;
import com.nextapply.users.entity.User;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserDataDeletionService {

    private final ActionReminderRepository actionReminderRepository;
    private final ApplicationActionRepository applicationActionRepository;
    private final ApplicationContactRepository applicationContactRepository;
    private final ApplicationStatusHistoryRepository applicationStatusHistoryRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final AdminEmailLogRepository adminEmailLogRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final CandidateCvRepository candidateCvRepository;
    private final CvSkillRepository cvSkillRepository;
    private final CvStorageService cvStorageService;

    public void deleteOwnedData(User user) {
        List<String> storageKeys = candidateCvRepository.findAllByUserOrderByDefaultCvDescCreatedAtDesc(user)
                .stream()
                .map(cv -> cv.getStorageKey())
                .filter(key -> key != null && !key.isBlank())
                .toList();

        actionReminderRepository.deleteAllByAction_Application_User(user);
        applicationActionRepository.deleteAllByApplication_User(user);
        applicationContactRepository.deleteAllByApplication_User(user);
        applicationStatusHistoryRepository.deleteAllByApplication_User(user);
        applicationStatusHistoryRepository.deleteAllByChangedByUser(user);
        applicationSkillAnalysisRepository.deleteAllByApplication_User(user);
        applicationSkillAnalysisRepository.deleteAllByCv_User(user);
        applicationRepository.deleteAllByUser(user);
        cvSkillRepository.deleteAllByCv_User(user);
        candidateCvRepository.deleteAllByUser(user);
        refreshTokenRepository.deleteAllByUser(user);
        passwordResetTokenRepository.deleteAllByUser(user);
        emailVerificationTokenRepository.deleteAllByUser(user);
        messageTemplateRepository.deleteAllByUser(user);
        adminEmailLogRepository.deleteAllByTargetUserOrSentByUser(user, user);
        adminAuditLogRepository.deleteAllByAdminUser(user);

        storageKeys.forEach(storageKey -> {
            try {
                cvStorageService.delete(storageKey);
            } catch (org.springframework.web.server.ResponseStatusException ignored) {
                // Database deletion has already succeeded; missing local files should not block account deletion.
            }
        });
    }
}
