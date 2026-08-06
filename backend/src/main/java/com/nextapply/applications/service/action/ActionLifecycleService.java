package com.nextapply.applications.service.action;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.CompleteActionRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.template.MessageTemplateTextSupport;
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.entity.User;
import java.time.Instant;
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
public class ActionLifecycleService {

    private final ApplicationActionRepository actionRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final FollowUpContinuationService followUpContinuationService;
    private final ActionSyncService actionSyncService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public ApplicationActionResponse markDone(User currentUser, UUID actionId, CompleteActionRequest request) {
        ApplicationAction action = findOwnedAction(actionId, currentUser);
        ensurePending(action);
        MessageTemplate selectedTemplate = resolveVisibleTemplate(currentUser, request);

        String note = request == null ? null : request.note();
        action.setStatus(ApplicationActionStatus.DONE);
        action.setCompletedAt(Instant.now());
        action.setSkippedAt(null);
        action.setCanceledAt(null);
        action.setCanceledByRule(false);
        action.setUsedMessageTemplateId(selectedTemplate == null ? null : selectedTemplate.getId());
        action.setUsedMessageTemplateNameSnapshot(selectedTemplate == null ? null : trimToNull(selectedTemplate.getName()));
        action.setMessageSubjectSnapshot(sanitizeSnapshot(request == null ? null : request.messageSubject()));
        action.setMessageBodySnapshot(sanitizeSnapshot(request == null ? null : request.messageBody()));
        action.setMessageVariantSnapshot(request == null ? null : request.messageVariant());
        action.setMessagePersonalizationSkillsSnapshot(resolveUsedSkillsSnapshot(request, action.getMessageBodySnapshot()));
        action.setUsedFitStatementSnapshot(resolveUsedFitStatementSnapshot(request, action.getMessageBodySnapshot()));
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Completion note", note));
        actionRepository.saveAndFlush(action);
        actionReminderService.cancelActiveReminders(action, "Action completed.");

        Application application = action.getApplication();
        if (action.getActionType() == ApplicationActionType.FOLLOW_UP_1) {
            followUpContinuationService.ensureFollowUp2(application);
        }
        actionSyncService.syncApplication(application);

        return ApplicationActionResponse.from(action, LocalDate.now());
    }

    @Transactional
    public ApplicationActionResponse markSkipped(User currentUser, UUID actionId, String note) {
        ApplicationAction action = findOwnedAction(actionId, currentUser);
        ensurePending(action);

        action.setStatus(ApplicationActionStatus.SKIPPED);
        action.setCompletedAt(null);
        action.setSkippedAt(Instant.now());
        action.setCanceledAt(null);
        action.setCanceledByRule(false);
        action.setUsedMessageTemplateId(null);
        action.setUsedMessageTemplateNameSnapshot(null);
        action.setMessageSubjectSnapshot(null);
        action.setMessageBodySnapshot(null);
        action.setMessageVariantSnapshot(null);
        action.setMessagePersonalizationSkillsSnapshot(List.of());
        action.setUsedFitStatementSnapshot(null);
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Skip note", note));
        actionRepository.saveAndFlush(action);
        actionReminderService.cancelActiveReminders(action, "Action skipped.");

        actionSyncService.syncApplication(action.getApplication());
        return ApplicationActionResponse.from(action, LocalDate.now());
    }

    @Transactional
    public ApplicationActionResponse markCanceled(User currentUser, UUID actionId, String note) {
        ApplicationAction action = findOwnedAction(actionId, currentUser);
        ensurePending(action);

        action.setStatus(ApplicationActionStatus.CANCELED);
        action.setCompletedAt(null);
        action.setSkippedAt(null);
        action.setCanceledAt(Instant.now());
        action.setCanceledByRule(false);
        action.setUsedMessageTemplateId(null);
        action.setUsedMessageTemplateNameSnapshot(null);
        action.setMessageSubjectSnapshot(null);
        action.setMessageBodySnapshot(null);
        action.setMessageVariantSnapshot(null);
        action.setMessagePersonalizationSkillsSnapshot(List.of());
        action.setUsedFitStatementSnapshot(null);
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Cancellation note", note));
        actionRepository.saveAndFlush(action);
        actionReminderService.cancelActiveReminders(action, "Action canceled.");

        actionSyncService.syncApplication(action.getApplication());
        return ApplicationActionResponse.from(action, LocalDate.now());
    }

    private ApplicationAction findOwnedAction(UUID actionId, User currentUser) {
        return actionRepository.findByIdAndApplication_User(actionId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action not found"));
    }

    private void ensurePending(ApplicationAction action) {
        if (action.getStatus() != ApplicationActionStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending actions can be updated");
        }
    }

    private String appendLifecycleNote(String existingSummary, String label, String note) {
        if (note == null || note.isBlank()) {
            return existingSummary;
        }

        String trimmedNote = note.trim();
        if (existingSummary == null || existingSummary.isBlank()) {
            return label + ": " + trimmedNote;
        }

        return existingSummary + "\n\n" + label + ": " + trimmedNote;
    }

    private MessageTemplate resolveVisibleTemplate(User currentUser, CompleteActionRequest request) {
        if (request == null || request.messageTemplateId() == null) {
            return null;
        }

        return messageTemplateRepository.findVisibleById(request.messageTemplateId(), currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message template not found"));
    }

    private String sanitizeSnapshot(String value) {
        return trimToNull(MessageTemplateTextSupport.sanitizeSnapshot(value));
    }

    private List<String> resolveUsedSkillsSnapshot(CompleteActionRequest request, String messageBodySnapshot) {
        if (request == null || request.messagePersonalizationSkills() == null || request.messagePersonalizationSkills().isEmpty()) {
            return List.of();
        }

        List<String> normalizedSkills;
        try {
            normalizedSkills = SkillTextSupport.normalizeSkillList(request.messagePersonalizationSkills(), 3);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select up to 3 relevant skills", exception);
        }

        return normalizedSkills.stream()
                .filter(skill -> SkillTextSupport.textContainsSkill(messageBodySnapshot, skill))
                .toList();
    }

    private String resolveUsedFitStatementSnapshot(CompleteActionRequest request, String messageBodySnapshot) {
        if (request == null || request.usedFitStatement() == null) {
            return null;
        }

        String normalizedFitStatement = trimToNull(SkillTextSupport.normalizePlainText(request.usedFitStatement()));
        if (normalizedFitStatement == null || !containsText(messageBodySnapshot, normalizedFitStatement)) {
            return null;
        }

        return normalizedFitStatement;
    }

    private boolean containsText(String container, String snippet) {
        if (container == null || snippet == null) {
            return false;
        }

        return container.toLowerCase().contains(snippet.toLowerCase());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
