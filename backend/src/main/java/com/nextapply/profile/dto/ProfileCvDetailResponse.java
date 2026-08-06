package com.nextapply.profile.dto;

import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.enums.CvAnalysisStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProfileCvDetailResponse(
        UUID id,
        String displayName,
        String originalFileName,
        String mimeType,
        long fileSize,
        CvAnalysisStatus analysisStatus,
        String analysisError,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt,
        Instant analyzedAt,
        List<CvSkillResponse> skills
) {

    public static ProfileCvDetailResponse from(CandidateCv cv) {
        return new ProfileCvDetailResponse(
                cv.getId(),
                cv.getDisplayName(),
                cv.getOriginalFileName(),
                cv.getMimeType(),
                cv.getFileSize(),
                cv.getAnalysisStatus(),
                cv.getAnalysisError(),
                cv.isDefaultCv(),
                cv.getCreatedAt(),
                cv.getUpdatedAt(),
                cv.getAnalyzedAt(),
                cv.getSkills() == null ? List.of() : cv.getSkills().stream().map(CvSkillResponse::from).toList()
        );
    }
}
