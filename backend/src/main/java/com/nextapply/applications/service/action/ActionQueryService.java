package com.nextapply.applications.service.action;

import com.nextapply.applications.dto.ActionsBoardResponse;
import com.nextapply.applications.dto.ActionSummaryResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.OverdueActionsResponse;
import com.nextapply.applications.dto.TodayActionsResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.Comparator;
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

    private static final Comparator<com.nextapply.applications.entity.ApplicationAction> RECOMMENDATION_ORDER =
            Comparator.comparing(
                            com.nextapply.applications.entity.ApplicationAction::getRecommendedFor,
                            Comparator.nullsLast(Comparator.naturalOrder())
                    )
                    .thenComparing(action -> priority(action.getActionType()))
                    .thenComparing(
                            com.nextapply.applications.entity.ApplicationAction::getCreatedAt,
                            Comparator.nullsLast(Comparator.naturalOrder())
                    );

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final ActionSyncService actionSyncService;

    @Transactional
    public ActionsBoardResponse getActionsBoard(User currentUser) {
        actionSyncService.syncActiveApplications(currentUser);

        LocalDate today = LocalDate.now();
        return new ActionsBoardResponse(
                findTodayActions(currentUser, today),
                findOverdueActions(currentUser, today)
        );
    }

    @Transactional
    public TodayActionsResponse getTodayActions(User currentUser) {
        actionSyncService.syncActiveApplications(currentUser);

        return new TodayActionsResponse(findTodayActions(currentUser, LocalDate.now()));
    }

    @Transactional
    public OverdueActionsResponse getOverdueActions(User currentUser) {
        actionSyncService.syncActiveApplications(currentUser);

        return new OverdueActionsResponse(findOverdueActions(currentUser, LocalDate.now()));
    }

    private List<ActionSummaryResponse> findTodayActions(User currentUser, LocalDate today) {
        return actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForOrderByCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .sorted(RECOMMENDATION_ORDER)
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();
    }

    private List<ActionSummaryResponse> findOverdueActions(User currentUser, LocalDate today) {
        return actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForBeforeOrderByRecommendedForAscCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .sorted(RECOMMENDATION_ORDER)
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();
    }

    @Transactional
    public List<ApplicationActionResponse> getApplicationActions(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        actionSyncService.syncApplication(application);

        LocalDate today = LocalDate.now();
        return loadSortedActions(application)
                .stream()
                .map(action -> ApplicationActionResponse.from(action, today))
                .toList();
    }

    public List<com.nextapply.applications.entity.ApplicationAction> loadSortedActions(Application application) {
        return actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application)
                .stream()
                .sorted(RECOMMENDATION_ORDER)
                .toList();
    }

    private static int priority(ApplicationActionType actionType) {
        return switch (actionType) {
            case FOLLOW_UP_1 -> 0;
            case FOLLOW_UP_2 -> 1;
            case NUDGE -> 2;
            case NOTE -> 3;
        };
    }
}
