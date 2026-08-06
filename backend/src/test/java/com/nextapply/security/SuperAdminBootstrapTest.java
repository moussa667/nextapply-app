package com.nextapply.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import com.nextapply.users.repository.UserRepository;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private SuperAdminBootstrap superAdminBootstrap;

    @Test
    void runCreatesOrPromotesConfiguredSuperAdmin() throws Exception {
        User existingUser = new User();
        existingUser.setId(UUID.randomUUID());
        existingUser.setEmail("owner@nextapply.app");
        existingUser.setRole(UserRole.USER);
        existingUser.setActive(false);
        existingUser.setSuspended(true);
        existingUser.setCreatedAt(Instant.now());

        setField(superAdminBootstrap, "email", "owner@nextapply.app");
        setField(superAdminBootstrap, "password", "Secure-Admin-123");
        setField(superAdminBootstrap, "firstName", "Owner");
        setField(superAdminBootstrap, "lastName", "Admin");

        when(userRepository.findByEmailIgnoreCase("owner@nextapply.app")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.encode("Secure-Admin-123")).thenReturn("encoded-password");

        superAdminBootstrap.run(new DefaultApplicationArguments(new String[0]));

        assertEquals(UserRole.SUPER_ADMIN, existingUser.getRole());
        assertTrue(existingUser.isActive());
        assertFalse(existingUser.isSuspended());
        assertTrue(existingUser.isEmailVerified());
        assertTrue(existingUser.getEmailVerifiedAt() != null);
        assertEquals("encoded-password", existingUser.getPasswordHash());
        verify(userRepository).saveAndFlush(existingUser);
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
