package com.nextapply.applications.controller;

import com.nextapply.applications.dto.ApplicationContactResponse;
import com.nextapply.applications.dto.ApplicationContactSuggestionResponse;
import com.nextapply.applications.dto.CreateApplicationContactRequest;
import com.nextapply.applications.dto.UpdateApplicationContactRequest;
import com.nextapply.applications.service.ApplicationContactService;
import com.nextapply.users.entity.User;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ApplicationContactController {

    private final ApplicationContactService contactService;

    @PostMapping("/api/v1/applications/{applicationId}/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationContactResponse create(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID applicationId,
            @Valid @RequestBody CreateApplicationContactRequest request
    ) {
        return contactService.create(currentUser, applicationId, request);
    }

    @GetMapping("/api/v1/applications/{applicationId}/contacts")
    public List<ApplicationContactResponse> list(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID applicationId
    ) {
        return contactService.list(currentUser, applicationId);
    }

    @GetMapping("/api/v1/applications/{applicationId}/contact-suggestions")
    public List<ApplicationContactSuggestionResponse> listCompanySuggestions(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID applicationId
    ) {
        return contactService.listCompanySuggestions(currentUser, applicationId);
    }

    @PutMapping("/api/v1/contacts/{contactId}")
    public ApplicationContactResponse update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID contactId,
            @Valid @RequestBody UpdateApplicationContactRequest request
    ) {
        return contactService.update(currentUser, contactId, request);
    }

    @DeleteMapping("/api/v1/contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID contactId
    ) {
        contactService.delete(currentUser, contactId);
    }
}
