package com.nextapply.admin.repository;

import com.nextapply.admin.entity.AdminAuditLog;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, UUID> {

    Page<AdminAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<AdminAuditLog> findTop20ByOrderByCreatedAtDesc();

    void deleteAllByAdminUser(User user);
}
