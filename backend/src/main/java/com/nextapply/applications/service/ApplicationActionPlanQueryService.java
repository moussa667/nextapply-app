package com.nextapply.applications.service;

import com.nextapply.applications.dto.ApplicationActionPlanResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.recommendation.RecommendationQueryService;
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
public class ApplicationActionPlanQueryService {

    private final ApplicationRepository applicationRepository;
    private final ActionSyncService actionSyncService;
    private final ActionQueryService actionQueryService;
    private final RecommendationQueryService recommendationQueryService;

    @Transactional
    public ApplicationActionPlanResponse getActionPlan(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        actionSyncService.syncApplication(application);

        LocalDate today = LocalDate.now();
        List<ApplicationAction> actions = actionQueryService.loadSortedActions(application);

        return new ApplicationActionPlanResponse(
                actions.stream().map(action -> ApplicationActionResponse.from(action, today)).toList(),
                recommendationQueryService.buildCurrentRecommendation(application, actions, today)
        );
    }
}
