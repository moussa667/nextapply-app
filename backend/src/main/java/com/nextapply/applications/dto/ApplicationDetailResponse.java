package com.nextapply.applications.dto;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.enums.ApplicationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record ApplicationDetailResponse(
        UUID id,
        String companyName,
        String jobTitle,
        LocalDate applicationDate,
        LocalTime applicationTime,
        LocalDate effectiveApplicationDate,
        String channel,
        ApplicationChannel applicationChannel,
        String location,
        ApplicationCompanyType companyType,
        String jobUrl,
        String notes,
        String jobDescription,
        ApplicationProcessSpeed processSpeed,
        LocalDate applicationClosingDate,
        LocalDate employerExpectedResponseDate,
        Instant responseReceivedAt,
        LocalDate nextExpectedContactDate,
        Integer employerResponseDelayDays,
        LocalDate doNotContactBefore,
        boolean employerSaysNoFollowUp,
        boolean rollingRecruitment,
        boolean urgentRecruitment,
        boolean explicitContactInvitation,
        String explicitInstructionNotes,
        UUID selectedCvId,
        List<String> requiredSkills,
        List<String> relevantSkills,
        String fitStatement,
        ApplicationSkillAnalysisResponse skillAnalysis,
        boolean hasDirectContact,
        boolean recruiterEmailKnown,
        boolean recruiterLinkedinKnown,
        ApplicationStatus currentStatus,
        boolean doNotFollowUp,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {

    public static ApplicationDetailResponse from(Application application) {
        return new ApplicationDetailResponse(
                application.getId(),
                application.getCompanyName(),
                application.getJobTitle(),
                application.getApplicationDate(),
                application.getApplicationTime(),
                application.getEffectiveApplicationDate(),
                application.getChannel(),
                application.getApplicationChannel(),
                application.getLocation(),
                ApplicationCompanyType.fromStoredValue(application.getCompanyType()),
                application.getJobUrl(),
                application.getNotes(),
                application.getJobDescription(),
                application.getProcessSpeed(),
                application.getApplicationClosingDate(),
                application.getEmployerExpectedResponseDate(),
                application.getResponseReceivedAt(),
                application.getNextExpectedContactDate(),
                application.getEmployerResponseDelayDays(),
                application.getDoNotContactBefore(),
                application.isEmployerSaysNoFollowUp(),
                application.isRollingRecruitment(),
                application.isUrgentRecruitment(),
                application.isExplicitContactInvitation(),
                application.getExplicitInstructionNotes(),
                application.getSelectedCv() == null ? null : application.getSelectedCv().getId(),
                application.getRequiredSkills() == null ? List.of() : List.copyOf(application.getRequiredSkills()),
                application.getRelevantSkills() == null ? List.of() : List.copyOf(application.getRelevantSkills()),
                application.getFitStatement(),
                ApplicationSkillAnalysisResponse.from(application.getSkillAnalysis()),
                application.isHasDirectContact(),
                application.isRecruiterEmailKnown(),
                application.isRecruiterLinkedinKnown(),
                application.getCurrentStatus(),
                application.isDoNotFollowUp(),
                application.isArchived(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}
