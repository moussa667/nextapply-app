package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.enums.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record CreateApplicationRequest(
        @NotBlank
        @Size(max = 150)
        String companyName,

        @NotBlank
        @Size(max = 150)
        String jobTitle,

        @NotNull
        LocalDate applicationDate,

        LocalTime applicationTime,

        @Size(max = 100)
        String channel,

        ApplicationChannel applicationChannel,

        @Size(max = 150)
        String location,

        ApplicationCompanyType companyType,

        @Size(max = 2048)
        String jobUrl,

        @Size(max = 5000)
        String notes,

        @Size(max = 20000)
        String jobDescription,

        ApplicationProcessSpeed processSpeed,

        LocalDate applicationClosingDate,

        LocalDate employerExpectedResponseDate,

        Instant responseReceivedAt,

        LocalDate nextExpectedContactDate,

        Integer employerResponseDelayDays,

        LocalDate doNotContactBefore,

        Boolean employerSaysNoFollowUp,

        Boolean rollingRecruitment,

        Boolean urgentRecruitment,

        Boolean explicitContactInvitation,

        @Size(max = 5000)
        String explicitInstructionNotes,

        UUID selectedCvId,

        @Size(max = 20)
        List<@NotBlank @Size(max = 80) String> requiredSkills,

        @Size(max = 4)
        List<@NotBlank @Size(max = 80) String> relevantSkills,

        @Size(max = 300)
        String fitStatement,

        Boolean hasDirectContact,

        Boolean recruiterEmailKnown,

        Boolean recruiterLinkedinKnown,

        ApplicationStatus currentStatus,

        boolean doNotFollowUp
) {
}
