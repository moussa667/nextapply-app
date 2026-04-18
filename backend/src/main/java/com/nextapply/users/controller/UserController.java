package com.nextapply.users.controller;

import com.nextapply.users.dto.CurrentUserResponse;
import com.nextapply.users.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    @GetMapping("/me")
    public CurrentUserResponse getCurrentUser(@AuthenticationPrincipal User currentUser) {
        return CurrentUserResponse.from(currentUser);
    }
}
