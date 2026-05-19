package com.nextapply.applications.service.action;

import com.nextapply.applications.dto.ActionSummaryResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.OverdueActionsResponse;
import com.nextapply.applications.dto.TodayActionsResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ActionQueryService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final ActionSyncService actionSyncService;

    @Transactional
    public TodayActionsResponse getTodayActions(User currentUser) {
        actionSyncService.syncActiveApplications(currentUser);

        LocalDate today = LocalDate.now();
        List<ActionSummaryResponse> actions = actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForOrderByCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();

        return new TodayActionsResponse(actions);
    }

    @Transactional
    public OverdueActionsResponse getOverdueActions(User currentUser) {
        actionSyncService.syncActiveApplications(currentUser);

        LocalDate today = LocalDate.now();
        List<ActionSummaryResponse> actions = actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForBeforeOrderByRecommendedForAscCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();

        return new OverdueActionsResponse(actions);
    }

    @Transactional
    public List<ApplicationActionResponse> getApplicationActions(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        actionSyncService.syncApplication(application);

        LocalDate today = LocalDate.now();
        return actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application)
                .stream()
                .map(action -> ApplicationActionResponse.from(action, today))
                .toList();
    }
}
