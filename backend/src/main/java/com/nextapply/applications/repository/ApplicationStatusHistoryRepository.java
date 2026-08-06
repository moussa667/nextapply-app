package com.nextapply.applications.repository;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationStatusHistory;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, UUID> {

    List<ApplicationStatusHistory> findAllByApplicationOrderByChangedAtDesc(Application application);

    void deleteAllByApplication_User(User user);

    void deleteAllByChangedByUser(User user);
}
