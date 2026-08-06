package com.nextapply.applications.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private ActionSyncService actionSyncService;

    @InjectMocks
    private ApplicationService applicationService;

    @Test
    void listDoesNotCrashWhenOptionalFiltersAreMissing() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Backend Engineer");
        application.setApplicationDate(LocalDate.of(2026, 5, 20));
        application.setEffectiveApplicationDate(LocalDate.of(2026, 5, 20));
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setArchived(false);
        application.setDoNotFollowUp(false);
        application.setCreatedAt(Instant.now());
        application.setUpdatedAt(Instant.now());

        when(applicationRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(application));

        List<ApplicationSummaryResponse> responses = applicationService.list(
                user,
                false,
                null,
                null,
                null,
                null
        );

        assertEquals(1, responses.size());
        assertEquals("Acme", responses.getFirst().companyName());
        verify(applicationRepository).findAll(any(Specification.class), any(Sort.class));
    }
}
