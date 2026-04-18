package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    List<Application> findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(User user, boolean archived);

    Optional<Application> findByIdAndUser(UUID id, User user);
}
