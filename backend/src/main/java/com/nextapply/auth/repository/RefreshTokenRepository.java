package com.nextapply.auth.repository;

import com.nextapply.auth.entity.RefreshToken;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findAllByUser(User user);

    List<RefreshToken> findAllByUserAndRevokedAtIsNullAndExpiresAtAfter(User user, Instant instant);

    void deleteAllByUser(User user);
}
