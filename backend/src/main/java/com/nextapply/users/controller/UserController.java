package com.nextapply.users.controller;

import com.nextapply.auth.dto.AuthOperationResponse;
import com.nextapply.users.dto.ChangePasswordRequest;
import com.nextapply.users.dto.CurrentUserResponse;
import com.nextapply.users.dto.UpdateCurrentUserRequest;
import com.nextapply.users.entity.User;
import com.nextapply.users.service.UserAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserAccountService userAccountService;

    @GetMapping("/me")
    public CurrentUserResponse getCurrentUser(@AuthenticationPrincipal User currentUser) {
        return CurrentUserResponse.from(currentUser);
    }

    @PatchMapping("/me")
    public CurrentUserResponse updateCurrentUser(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody UpdateCurrentUserRequest request
    ) {
        return userAccountService.updateCurrentUser(currentUser, request);
    }

    @PostMapping("/me/change-password")
    public AuthOperationResponse changePassword(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        return userAccountService.changePassword(currentUser, request);
    }

    @DeleteMapping("/me")
    public AuthOperationResponse deleteCurrentUser(@AuthenticationPrincipal User currentUser) {
        return userAccountService.deleteCurrentUser(currentUser);
    }
}
