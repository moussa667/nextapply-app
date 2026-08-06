package com.nextapply.profile.dto;

import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.enums.CvAnalysisStatus;
import java.time.Instant;
import java.util.UUID;

public record ProfileCvSummaryResponse(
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
        int detectedSkillsCount,
        int verifiedSkillsCount
) {

    public static ProfileCvSummaryResponse from(CandidateCv cv) {
        int detectedSkillsCount = cv.getSkills() == null ? 0 : cv.getSkills().size();
        int verifiedSkillsCount = cv.getSkills() == null
                ? 0
                : (int) cv.getSkills().stream().filter(skill -> skill.isVerified() || skill.isManuallyAdded()).count();

        return new ProfileCvSummaryResponse(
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
                detectedSkillsCount,
                verifiedSkillsCount
        );
    }
}
