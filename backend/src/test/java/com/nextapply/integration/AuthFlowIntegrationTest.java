package com.nextapply.integration;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.service.AuthNotificationService;
import com.nextapply.support.AbstractIntegrationTest;
import com.nextapply.users.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class AuthFlowIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private AuthNotificationService authNotificationService;

    @BeforeEach
    void resetNotificationMock() {
        reset(authNotificationService);
    }

    @Test
    void registerVerifyRefreshAndLogoutFlowWorksEndToEnd() throws Exception {
        String email = uniqueEmail("auth-flow");
        String password = "demo-pass-123";

        MvcResult registerResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "firstName", "Moussa",
                                        "lastName", "Bouare",
                                        "email", email.toUpperCase(),
                                        "password", password,
                                        "confirmPassword", password
                                )))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email))
                .andReturn();

        AuthResponse registered = read(registerResult, AuthResponse.class);
        ArgumentCaptor<String> verificationTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(authNotificationService).sendEmailVerification(any(User.class), verificationTokenCaptor.capture());

        mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/auth/verify-email")
                                .param("token", verificationTokenCaptor.getValue())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        MvcResult loginResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "email", email,
                                        "password", password
                                )))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.emailVerified").value(true))
                .andReturn();

        AuthResponse loggedIn = read(loginResult, AuthResponse.class);

        MvcResult refreshResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of("refreshToken", loggedIn.refreshToken())))
                )
                .andExpect(status().isOk())
                .andReturn();

        AuthResponse refreshed = read(refreshResult, AuthResponse.class);
        assertNotEquals(loggedIn.refreshToken(), refreshed.refreshToken());
        assertNotEquals(registered.refreshToken(), refreshed.refreshToken());

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/logout")
                                .header("Authorization", bearer(refreshed.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of("refreshToken", refreshed.refreshToken())))
                )
                .andExpect(status().isNoContent());

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of("refreshToken", refreshed.refreshToken())))
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid refresh token"));
    }

    @Test
    void forgotAndResetPasswordFlowReplacesTheOldCredentials() throws Exception {
        String email = uniqueEmail("reset-flow");
        String initialPassword = "demo-pass-123";
        String nextPassword = "demo-pass-456";

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "firstName", "Reset",
                                        "lastName", "Candidate",
                                        "email", email,
                                        "password", initialPassword,
                                        "confirmPassword", initialPassword
                                )))
                )
                .andExpect(status().isCreated());

        reset(authNotificationService);

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of("email", email)))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<String> resetTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(authNotificationService).sendPasswordReset(any(User.class), resetTokenCaptor.capture());

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "token", resetTokenCaptor.getValue(),
                                        "newPassword", nextPassword,
                                        "confirmPassword", nextPassword
                                )))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "email", email,
                                        "password", initialPassword
                                )))
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"));

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(java.util.Map.of(
                                        "email", email,
                                        "password", nextPassword
                                )))
                )
                .andExpect(status().isOk());
    }
}
