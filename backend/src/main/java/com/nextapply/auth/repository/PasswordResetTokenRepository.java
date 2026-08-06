package com.nextapply.auth.repository;

import com.nextapply.auth.entity.PasswordResetToken;
import com.nextapply.users.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    void deleteAllByUserAndUsedAtIsNull(User user);

    void deleteAllByUser(User user);
}
