package com.nextapply.applications.repository;

import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderStatus;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActionReminderRepository extends JpaRepository<ActionReminder, UUID> {

    List<ActionReminder> findAllByActionOrderByScheduledForAscCreatedAtAsc(ApplicationAction action);

    List<ActionReminder> findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
            Collection<ActionReminderStatus> statuses,
            Instant scheduledFor
    );

    @EntityGraph(attributePaths = {"action", "action.application"})
    List<ActionReminder> findTop20ByAction_Application_UserAndChannelAndStatusAndReadAtIsNullOrderBySentAtDescCreatedAtDesc(
            User user,
            ActionReminderChannel channel,
            ActionReminderStatus status
    );

    @EntityGraph(attributePaths = {"action", "action.application"})
    List<ActionReminder> findAllByAction_Application_UserAndChannelAndStatusAndReadAtIsNullOrderBySentAtDescCreatedAtDesc(
            User user,
            ActionReminderChannel channel,
            ActionReminderStatus status
    );

    long countByAction_Application_UserAndChannelAndStatusAndReadAtIsNull(
            User user,
            ActionReminderChannel channel,
            ActionReminderStatus status
    );

    boolean existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
            User user,
            ActionReminderChannel channel,
            ActionReminderType reminderType,
            ActionReminderStatus status,
            Instant sentAtFromInclusive,
            Instant sentAtToExclusive
    );

    Optional<ActionReminder> findByIdAndAction_Application_User(UUID id, User user);

    void deleteAllByAction_Application_User(User user);
}
