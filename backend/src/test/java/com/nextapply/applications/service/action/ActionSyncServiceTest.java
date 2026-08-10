package com.nextapply.applications.service.action;

import static org.mockito.Mockito.verify;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.repository.ApplicationRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActionSyncServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionPlanningService planningService;

    @InjectMocks
    private ActionSyncService actionSyncService;

    @Test
    void blockedApplicationCancelsPendingActionsInsteadOfGeneratingNewOnes() {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setDoNotFollowUp(true);

        org.mockito.Mockito.when(applicationRepository.findByIdForUpdate(application.getId()))
                .thenReturn(Optional.of(application));

        actionSyncService.syncApplication(application);

        verify(applicationRepository).findByIdForUpdate(application.getId());
        verify(planningService).reconcile(application);
    }
}
