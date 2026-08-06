package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.profile.entity.CandidateCv;
import jakarta.persistence.LockModeType;
import com.nextapply.users.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, UUID>, JpaSpecificationExecutor<Application> {

    List<Application> findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(User user, boolean archived);

    List<Application> findAllByUserAndArchivedFalseAndCurrentStatusIn(User user, Collection<ApplicationStatus> statuses);

    List<Application> findTop5ByUserOrderByUpdatedAtDescCreatedAtDesc(User user);

    Optional<Application> findByIdAndUser(UUID id, User user);

    List<Application> findAllByUserAndSelectedCv(User user, CandidateCv selectedCv);

    void deleteAllByUser(User user);

    long countByUser(User user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from Application application where application.id = :id")
    Optional<Application> findByIdForUpdate(@Param("id") UUID id);
}
