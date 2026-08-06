package com.nextapply.setup.controller;

import com.nextapply.setup.dto.SetupAdminRequest;
import com.nextapply.setup.service.SetupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/setup")
@RequiredArgsConstructor
public class SetupController {

    private final SetupService setupService;

    @PostMapping("/admin")
    @ResponseStatus(HttpStatus.CREATED)
    public void createFirstAdmin(@Valid @RequestBody SetupAdminRequest request) {
        setupService.createFirstAdmin(request);
    }
}
