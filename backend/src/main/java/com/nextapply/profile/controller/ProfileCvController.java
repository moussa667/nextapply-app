package com.nextapply.profile.controller;

import com.nextapply.profile.dto.CreateCvSkillRequest;
import com.nextapply.profile.dto.CvSkillResponse;
import com.nextapply.profile.dto.ProfileCvDetailResponse;
import com.nextapply.profile.dto.ProfileCvSummaryResponse;
import com.nextapply.profile.dto.UpdateCvSkillRequest;
import com.nextapply.profile.service.ProfileCvService;
import com.nextapply.users.entity.User;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/profile/cvs")
@RequiredArgsConstructor
public class ProfileCvController {

    private final ProfileCvService profileCvService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileCvDetailResponse upload(
            @AuthenticationPrincipal User currentUser,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "displayName", required = false) String displayName
    ) {
        return profileCvService.upload(currentUser, file, displayName);
    }

    @GetMapping
    public List<ProfileCvSummaryResponse> list(@AuthenticationPrincipal User currentUser) {
        return profileCvService.list(currentUser);
    }

    @GetMapping("/{cvId}")
    public ProfileCvDetailResponse getDetail(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId
    ) {
        return profileCvService.getDetail(currentUser, cvId);
    }

    @DeleteMapping("/{cvId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId
    ) {
        profileCvService.delete(currentUser, cvId);
    }

    @PatchMapping("/{cvId}/default")
    public ProfileCvDetailResponse makeDefault(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId
    ) {
        return profileCvService.makeDefault(currentUser, cvId);
    }

    @PostMapping("/{cvId}/reanalyze")
    public ProfileCvDetailResponse reanalyze(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId
    ) {
        return profileCvService.reanalyze(currentUser, cvId);
    }

    @PostMapping("/{cvId}/skills")
    @ResponseStatus(HttpStatus.CREATED)
    public CvSkillResponse addManualSkill(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId,
            @Valid @org.springframework.web.bind.annotation.RequestBody CreateCvSkillRequest request
    ) {
        return profileCvService.addManualSkill(currentUser, cvId, request);
    }

    @PatchMapping("/{cvId}/skills/{skillId}")
    public CvSkillResponse updateSkill(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId,
            @PathVariable UUID skillId,
            @Valid @org.springframework.web.bind.annotation.RequestBody UpdateCvSkillRequest request
    ) {
        return profileCvService.updateSkill(currentUser, cvId, skillId, request);
    }

    @DeleteMapping("/{cvId}/skills/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID cvId,
            @PathVariable UUID skillId
    ) {
        profileCvService.deleteSkill(currentUser, cvId, skillId);
    }
}
