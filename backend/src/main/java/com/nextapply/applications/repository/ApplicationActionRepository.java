package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationActionRepository extends JpaRepository<ApplicationAction, UUID> {

    List<ApplicationAction> findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(Application application);

    List<ApplicationAction> findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
            Application application,
            ApplicationActionStatus status
    );

    Optional<ApplicationAction> findFirstByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
            Application application,
            ApplicationActionStatus status
    );

    Optional<ApplicationAction> findFirstByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
            Application application,
            ApplicationActionType actionType,
            ApplicationActionStatus status
    );

    List<ApplicationAction> findAllByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
            Application application,
            ApplicationActionType actionType,
            ApplicationActionStatus status
    );

    List<ApplicationAction> findAllByApplicationAndActionTypeInAndStatusOrderByRecommendedForAscCreatedAtAsc(
            Application application,
            Collection<ApplicationActionType> actionTypes,
            ApplicationActionStatus status
    );

    Optional<ApplicationAction> findByIdAndApplication_User(UUID id, User user);

    boolean existsByApplicationAndActionTypeAndStatus(
            Application application,
            ApplicationActionType actionType,
            ApplicationActionStatus status
    );

    long countByApplicationAndActionTypeInAndStatusIn(
            Application application,
            Collection<ApplicationActionType> actionTypes,
            Collection<ApplicationActionStatus> statuses
    );

    long countByApplication_User(User user);

    long countByApplication_UserAndStatus(User user, ApplicationActionStatus status);

    long countByStatusAndRecommendedForAndApplication_ArchivedFalse(
            ApplicationActionStatus status,
            LocalDate recommendedFor
    );

    long countByStatusAndRecommendedForBeforeAndApplication_ArchivedFalse(
            ApplicationActionStatus status,
            LocalDate recommendedFor
    );

    List<ApplicationAction> findTop10ByApplication_UserOrderByUpdatedAtDescCreatedAtDesc(User user);

    List<ApplicationAction> findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForOrderByCreatedAtAsc(
            User user,
            ApplicationActionStatus status,
            LocalDate recommendedFor
    );

    List<ApplicationAction> findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForBeforeOrderByRecommendedForAscCreatedAtAsc(
            User user,
            ApplicationActionStatus status,
            LocalDate recommendedFor
    );

    List<ApplicationAction> findAllByApplication_UserAndApplication_ArchivedFalseAndStatusOrderByRecommendedForAscCreatedAtAsc(
            User user,
            ApplicationActionStatus status
    );

    void deleteAllByApplication_User(User user);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ApplicationAction action
            set action.targetContact = null
            where action.targetContact = :contact
            """)
    int clearTargetContact(@Param("contact") ApplicationContact contact);
}
