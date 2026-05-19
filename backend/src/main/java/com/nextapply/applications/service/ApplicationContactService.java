package com.nextapply.applications.service;

import com.nextapply.applications.dto.ApplicationContactResponse;
import com.nextapply.applications.dto.CreateApplicationContactRequest;
import com.nextapply.applications.dto.UpdateApplicationContactRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ApplicationContactService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationContactRepository contactRepository;
    private final ActionSyncService actionSyncService;

    @Transactional
    public ApplicationContactResponse create(
            User currentUser,
            UUID applicationId,
            CreateApplicationContactRequest request
    ) {
        Application application = findOwnedApplication(applicationId, currentUser);

        ApplicationContact contact = new ApplicationContact();
        contact.setApplication(application);
        applyCreateFields(contact, request);

        if (contact.isPrimaryContact()) {
            clearPrimaryContacts(application);
        }

        ApplicationContact savedContact = contactRepository.saveAndFlush(contact);
        actionSyncService.syncApplication(application);
        return ApplicationContactResponse.from(savedContact);
    }

    @Transactional(readOnly = true)
    public List<ApplicationContactResponse> list(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        return contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application)
                .stream()
                .map(ApplicationContactResponse::from)
                .toList();
    }

    @Transactional
    public ApplicationContactResponse update(
            User currentUser,
            UUID contactId,
            UpdateApplicationContactRequest request
    ) {
        ApplicationContact contact = findOwnedContact(contactId, currentUser);
        applyUpdateFields(contact, request);

        if (contact.isPrimaryContact()) {
            clearPrimaryContactsExcept(contact.getApplication(), contact.getId());
        }

        ApplicationContact savedContact = contactRepository.saveAndFlush(contact);
        actionSyncService.syncApplication(savedContact.getApplication());
        return ApplicationContactResponse.from(savedContact);
    }

    @Transactional
    public void delete(User currentUser, UUID contactId) {
        ApplicationContact contact = findOwnedContact(contactId, currentUser);
        Application application = contact.getApplication();
        contactRepository.delete(contact);
        contactRepository.flush();
        actionSyncService.syncApplication(application);
    }

    private Application findOwnedApplication(UUID applicationId, User currentUser) {
        return applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    }

    private ApplicationContact findOwnedContact(UUID contactId, User currentUser) {
        return contactRepository.findByIdAndApplication_User(contactId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found"));
    }

    private void applyCreateFields(ApplicationContact contact, CreateApplicationContactRequest request) {
        contact.setFullName(request.fullName().trim());
        contact.setEmail(trimToNull(request.email()));
        contact.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        contact.setRoleOrTitle(trimToNull(request.roleOrTitle()));
        contact.setContactType(request.contactType());
        contact.setNotes(trimToNull(request.notes()));
        contact.setPrimaryContact(request.primaryContact());
    }

    private void applyUpdateFields(ApplicationContact contact, UpdateApplicationContactRequest request) {
        contact.setFullName(request.fullName().trim());
        contact.setEmail(trimToNull(request.email()));
        contact.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        contact.setRoleOrTitle(trimToNull(request.roleOrTitle()));
        contact.setContactType(request.contactType());
        contact.setNotes(trimToNull(request.notes()));
        contact.setPrimaryContact(request.primaryContact());
    }

    private void clearPrimaryContacts(Application application) {
        contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application)
                .forEach(contact -> contact.setPrimaryContact(false));
    }

    private void clearPrimaryContactsExcept(Application application, UUID contactId) {
        contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application)
                .stream()
                .filter(contact -> !contact.getId().equals(contactId))
                .forEach(contact -> contact.setPrimaryContact(false));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
