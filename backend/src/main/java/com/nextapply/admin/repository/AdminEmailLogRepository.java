package com.nextapply.admin.repository;

import com.nextapply.admin.entity.AdminEmailLog;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminEmailLogRepository extends JpaRepository<AdminEmailLog, UUID> {

    Page<AdminEmailLog> findAllByOrderBySentAtDesc(Pageable pageable);

    List<AdminEmailLog> findTop10ByOrderBySentAtDesc();

    void deleteAllByTargetUserOrSentByUser(User targetUser, User sentByUser);
}
