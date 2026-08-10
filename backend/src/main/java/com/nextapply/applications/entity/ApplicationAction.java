package com.nextapply.applications.entity;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import com.nextapply.shared.persistence.StringListJsonConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "application_actions")
public class ApplicationAction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 50)
    private ApplicationActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ApplicationActionStatus status;

    @Column(name = "recommended_for")
    private LocalDate recommendedFor;

    @Column(name = "recommended_from")
    private LocalDate recommendedFrom;

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(name = "recommended_until")
    private LocalDate recommendedUntil;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "skipped_at")
    private Instant skippedAt;

    @Column(name = "canceled_by_rule", nullable = false)
    private boolean canceledByRule;

    @Column(name = "reasoning_summary", columnDefinition = "TEXT")
    private String reasoningSummary;

    @Column(name = "reasoning_code", length = 100)
    private String reasoningCode;

    @Column(name = "reasoning_details", columnDefinition = "TEXT")
    private String reasoningDetails;

    @Column(name = "scheduling_policy_version", length = 50)
    private String schedulingPolicyVersion;

    @Column(name = "blocked_reason", length = 255)
    private String blockedReason;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private ApplicationActionChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_mode", nullable = false, length = 30)
    private ApplicationActionReminderMode reminderMode = ApplicationActionReminderMode.NORMAL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_contact_id")
    private ApplicationContact targetContact;

    @Column(name = "used_message_template_id")
    private UUID usedMessageTemplateId;

    @Column(name = "used_message_template_name_snapshot", length = 150)
    private String usedMessageTemplateNameSnapshot;

    @Column(name = "message_subject_snapshot", length = 255)
    private String messageSubjectSnapshot;

    @Column(name = "message_body_snapshot", columnDefinition = "TEXT")
    private String messageBodySnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_variant_snapshot", length = 50)
    private MessageTemplateVariantStyle messageVariantSnapshot;

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "message_personalization_skills_snapshot", columnDefinition = "TEXT")
    private List<String> messagePersonalizationSkillsSnapshot = new ArrayList<>();

    @Column(name = "used_fit_statement_snapshot", columnDefinition = "TEXT")
    private String usedFitStatementSnapshot;

    @Column(name = "primary_reminder_sent_at")
    private Instant primaryReminderSentAt;

    @Column(name = "final_reminder_sent_at")
    private Instant finalReminderSentAt;

    @Column(name = "manually_rescheduled", nullable = false)
    private boolean manuallyRescheduled;

    @Column(name = "original_target_date")
    private LocalDate originalTargetDate;

    @Column(name = "rescheduled_at")
    private Instant rescheduledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public ApplicationActionTimingStatus resolveTimingStatus(LocalDate today) {
        if (status == null) {
            return ApplicationActionTimingStatus.UPCOMING;
        }

        return switch (status) {
            case DONE -> ApplicationActionTimingStatus.DONE;
            case SKIPPED -> ApplicationActionTimingStatus.SKIPPED;
            case CANCELED -> ApplicationActionTimingStatus.CANCELED;
            case PENDING -> resolvePendingTimingStatus(today);
        };
    }

    private ApplicationActionTimingStatus resolvePendingTimingStatus(LocalDate today) {
        if (blockedReason != null && !blockedReason.isBlank()) {
            return ApplicationActionTimingStatus.BLOCKED;
        }

        LocalDate start = recommendedFrom != null
                ? recommendedFrom
                : (targetDate != null ? targetDate : recommendedFor);
        LocalDate target = targetDate != null ? targetDate : recommendedFor;
        LocalDate end = recommendedUntil != null
                ? recommendedUntil
                : (target != null ? target : start);

        if (today == null || start == null || target == null || end == null) {
            return ApplicationActionTimingStatus.UPCOMING;
        }

        if (today.isBefore(start)) {
            return ApplicationActionTimingStatus.UPCOMING;
        }

        if (today.isEqual(target)) {
            return ApplicationActionTimingStatus.DUE_TODAY;
        }

        if (today.isBefore(target)) {
            return ApplicationActionTimingStatus.AVAILABLE;
        }

        if (!today.isAfter(end)) {
            return ApplicationActionTimingStatus.WITHIN_WINDOW;
        }

        return ApplicationActionTimingStatus.OVERDUE;
    }
}
