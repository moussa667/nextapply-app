package com.nextapply.applications.controller;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.ApplicationActionPlanResponse;
import com.nextapply.applications.dto.ApplicationDetailResponse;
import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.dto.ApplicationStatusHistoryResponse;
import com.nextapply.applications.dto.AnalyzeJobOfferRequest;
import com.nextapply.applications.dto.JobOfferAnalysisResponse;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.applications.dto.ChangeApplicationStatusRequest;
import com.nextapply.applications.dto.CreateApplicationRequest;
import com.nextapply.applications.dto.UpdateApplicationRequest;
import com.nextapply.applications.enums.ApplicationListSort;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.service.ApplicationService;
import com.nextapply.applications.service.ApplicationActionPlanQueryService;
import com.nextapply.applications.service.ApplicationSkillAnalysisService;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.recommendation.RecommendationQueryService;
import com.nextapply.applications.service.template.MessageTemplateSuggestionService;
import com.nextapply.users.entity.User;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;
    private final ApplicationActionPlanQueryService applicationActionPlanQueryService;
    private final ApplicationSkillAnalysisService applicationSkillAnalysisService;
    private final ActionQueryService actionQueryService;
    private final RecommendationQueryService recommendationQueryService;
    private final MessageTemplateSuggestionService messageTemplateSuggestionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationDetailResponse create(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody CreateApplicationRequest request
    ) {
        return applicationService.create(currentUser, request);
    }

    @GetMapping
    public List<ApplicationSummaryResponse> list(
            @AuthenticationPrincipal User currentUser,
            @RequestParam(defaultValue = "false") boolean archived,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Boolean doNotFollowUp,
            @RequestParam(defaultValue = "UPDATED_AT_DESC") ApplicationListSort sort
    ) {
        return applicationService.list(currentUser, archived, q, status, doNotFollowUp, sort);
    }

    @GetMapping("/{id}")
    public ApplicationDetailResponse getDetail(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return applicationService.getDetail(currentUser, id);
    }

    @PutMapping("/{id}")
    public ApplicationDetailResponse update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateApplicationRequest request
    ) {
        return applicationService.update(currentUser, id, request);
    }

    @PatchMapping("/{id}/archive")
    public ApplicationDetailResponse archive(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return applicationService.archive(currentUser, id);
    }

    @PatchMapping("/{id}/unarchive")
    public ApplicationDetailResponse unarchive(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return applicationService.unarchive(currentUser, id);
    }

    @PatchMapping("/{id}/status")
    public ApplicationDetailResponse changeStatus(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody ChangeApplicationStatusRequest request
    ) {
        return applicationService.changeStatus(currentUser, id, request);
    }

    @GetMapping("/{id}/status-history")
    public List<ApplicationStatusHistoryResponse> listStatusHistory(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return applicationService.listStatusHistory(currentUser, id);
    }

    @GetMapping("/{id}/actions")
    public List<ApplicationActionResponse> listActions(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return actionQueryService.getApplicationActions(currentUser, id);
    }

    @GetMapping("/{id}/action-plan")
    public ApplicationActionPlanResponse getActionPlan(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return applicationActionPlanQueryService.getActionPlan(currentUser, id);
    }

    @GetMapping("/{id}/recommendation")
    public ApplicationRecommendationResponse getRecommendation(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id
    ) {
        return recommendationQueryService.getCurrentRecommendation(currentUser, id);
    }

    @GetMapping("/{id}/suggested-templates")
    public SuggestedMessageTemplatesResponse getSuggestedTemplates(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @RequestParam UUID actionId
    ) {
        return messageTemplateSuggestionService.getSuggestedTemplates(currentUser, id, actionId);
    }

    @PostMapping("/offer-analysis")
    public JobOfferAnalysisResponse analyzeOffer(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody AnalyzeJobOfferRequest request
    ) {
        return applicationSkillAnalysisService.preview(currentUser, request);
    }
}
