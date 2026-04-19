package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.users.entity.User;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RecommendationQueryService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionGeneratorService actionGeneratorService;

    @Transactional
    public ApplicationRecommendationResponse getCurrentRecommendation(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        RecommendationGenerationResult result = actionGeneratorService.generateCurrentRecommendation(application);
        if (result.blocked()) {
            return ApplicationRecommendationResponse.blocked(result.blockingReason());
        }

        if (result.action() == null) {
            return ApplicationRecommendationResponse.none(result.reasoningSummary());
        }

        return toResponse(result.action());
    }

    private ApplicationRecommendationResponse toResponse(ApplicationAction action) {
        return new ApplicationRecommendationResponse(
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getReasoningSummary(),
                false,
                null
        );
    }
}
