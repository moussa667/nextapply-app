package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationContactRepository extends JpaRepository<ApplicationContact, UUID> {

    List<ApplicationContact> findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(Application application);

    Optional<ApplicationContact> findByIdAndApplication_User(UUID id, User user);

    Optional<ApplicationContact> findFirstByApplicationAndPrimaryContactTrueOrderByCreatedAtAsc(Application application);

    boolean existsByApplication(Application application);
}
