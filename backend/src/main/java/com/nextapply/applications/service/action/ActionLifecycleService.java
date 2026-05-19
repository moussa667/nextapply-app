package com.nextapply.applications.service.action;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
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
    private final FollowUpContinuationService followUpContinuationService;
    private final ActionSyncService actionSyncService;

    @Transactional
    public ApplicationActionResponse markDone(User currentUser, UUID actionId, String note) {
        ApplicationAction action = findOwnedAction(actionId, currentUser);
        ensurePending(action);

        action.setStatus(ApplicationActionStatus.DONE);
        action.setCompletedAt(Instant.now());
        action.setSkippedAt(null);
        action.setCanceledAt(null);
        action.setCanceledByRule(false);
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Completion note", note));
        actionRepository.saveAndFlush(action);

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
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Skip note", note));
        actionRepository.saveAndFlush(action);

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
        action.setReasoningSummary(appendLifecycleNote(action.getReasoningSummary(), "Cancellation note", note));
        actionRepository.saveAndFlush(action);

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
}
