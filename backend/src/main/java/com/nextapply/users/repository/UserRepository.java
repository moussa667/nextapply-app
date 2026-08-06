package com.nextapply.users.repository;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    long countByCreatedAtGreaterThanEqual(Instant createdAt);

    long countByLastSeenAtGreaterThanEqual(Instant lastSeenAt);

    long countByEmailVerifiedFalse();

    long countBySuspendedTrue();

    long countByRoleAndActiveTrueAndSuspendedFalse(UserRole role);

    List<User> findTop5ByOrderByCreatedAtDesc();

    List<User> findTop5ByEmailVerifiedTrueAndEmailVerifiedAtIsNotNullOrderByEmailVerifiedAtDesc();

    List<User> findTop5ByLastSeenAtIsNotNullOrderByLastSeenAtDesc();

    List<User> findAllByOrderByCreatedAtDesc();

    List<User> findAllByActiveTrueAndSuspendedFalseOrderByCreatedAtDesc();

    List<User> findAllByEmailVerifiedFalseOrderByCreatedAtDesc();

    Page<User> findAll(Pageable pageable);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update User user
            set user.lastSeenAt = :now
            where user.id = :userId
              and (user.lastSeenAt is null or user.lastSeenAt < :threshold)
            """)
    int touchLastSeenIfBefore(
            @Param("userId") UUID userId,
            @Param("now") Instant now,
            @Param("threshold") Instant threshold
    );
}
