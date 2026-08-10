package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApplicationActionGeneratorService {

    private final ApplicationActionRepository actionRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationActionPlanningService planningService;

    @Transactional
    public RecommendationGenerationResult generateCurrentRecommendation(Application application) {
        if (application == null || application.getId() == null) {
            return RecommendationGenerationResult.none("Application context is missing.");
        }

        Application lockedApplication = applicationRepository.findByIdForUpdate(application.getId())
                .orElse(application);
        planningService.reconcile(lockedApplication);
        return actionRepository.findFirstByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        lockedApplication,
                        ApplicationActionStatus.PENDING
                )
                .map(RecommendationGenerationResult::action)
                .orElseGet(() -> RecommendationGenerationResult.none("No follow-up or nudge is currently recommended."));
    }
}
