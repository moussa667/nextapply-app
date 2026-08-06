package com.nextapply.applications.service;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApplicationArchiveStateService {

    private static final Set<ApplicationStatus> AUTO_ARCHIVED_STATUSES = EnumSet.of(
            ApplicationStatus.REJECTED,
            ApplicationStatus.HIRED
    );

    private final ApplicationRepository applicationRepository;
    private final ActionSyncService actionSyncService;

    public boolean shouldAutoArchive(ApplicationStatus status) {
        return status != null && AUTO_ARCHIVED_STATUSES.contains(status);
    }

    @Transactional
    public void normalizeAutoArchivedApplications(User currentUser) {
        List<Application> staleApplications = applicationRepository
                .findAllByUserAndArchivedFalseAndCurrentStatusIn(currentUser, AUTO_ARCHIVED_STATUSES);

        if (staleApplications.isEmpty()) {
            return;
        }

        staleApplications.forEach(application -> application.setArchived(true));
        List<Application> savedApplications = applicationRepository.saveAllAndFlush(staleApplications);
        savedApplications.forEach(actionSyncService::syncApplication);
    }

    @Transactional
    public Application normalizeArchiveState(Application application) {
        if (application == null || application.isArchived() || !shouldAutoArchive(application.getCurrentStatus())) {
            return application;
        }

        application.setArchived(true);
        Application savedApplication = applicationRepository.saveAndFlush(application);
        actionSyncService.syncApplication(savedApplication);
        return savedApplication;
    }
}
