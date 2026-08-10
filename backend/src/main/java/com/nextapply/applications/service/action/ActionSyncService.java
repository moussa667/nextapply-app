package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActionSyncService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionPlanningService planningService;

    @Transactional
    public void syncActiveApplications(User currentUser) {
        planningService.reconcileActiveApplications(currentUser);
    }

    @Transactional
    public void syncApplication(Application application) {
        if (application == null || application.getId() == null) {
            return;
        }

        Application lockedApplication = applicationRepository.findByIdForUpdate(application.getId()).orElse(application);
        planningService.reconcile(lockedApplication);
    }
}
