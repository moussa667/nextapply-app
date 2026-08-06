package com.nextapply.auth.repository;

import com.nextapply.auth.entity.EmailVerificationToken;
import com.nextapply.users.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {

    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);

    void deleteAllByUserAndUsedAtIsNull(User user);

    void deleteAllByUser(User user);
}
