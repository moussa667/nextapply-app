package com.nextapply.security;

import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserActivityService {

    private final UserRepository userRepository;

    @Value("${app.user-activity.last-seen-throttle-seconds:300}")
    private long lastSeenThrottleSeconds;

    @Transactional
    public void touchLastSeen(UUID userId) {
        Instant now = Instant.now();
        Instant threshold = now.minusSeconds(Math.max(lastSeenThrottleSeconds, 0));
        userRepository.touchLastSeenIfBefore(userId, now, threshold);
    }
}
