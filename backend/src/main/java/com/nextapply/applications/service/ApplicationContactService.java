package com.nextapply.applications.service;

import com.nextapply.applications.dto.ApplicationContactResponse;
import com.nextapply.applications.dto.ApplicationContactSuggestionResponse;
import com.nextapply.applications.dto.CreateApplicationContactRequest;
import com.nextapply.applications.dto.UpdateApplicationContactRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationContactChannel;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ApplicationContactService {

    private static final Comparator<ApplicationContact> COMPANY_CONTACT_CANDIDATE_ORDER =
            Comparator.comparing(ApplicationContact::isPrimaryContact)
                    .reversed()
                    .thenComparing(ApplicationContact::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(ApplicationContact::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));

    private final ApplicationRepository applicationRepository;
    private final ApplicationContactRepository contactRepository;
    private final ApplicationActionRepository actionRepository;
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

    @Transactional(readOnly = true)
    public List<ApplicationContactSuggestionResponse> listCompanySuggestions(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        List<ApplicationContact> candidates =
                contactRepository
                        .findAllByApplication_UserAndApplication_CompanyNameIgnoreCaseAndApplication_IdNotOrderByPrimaryContactDescUpdatedAtDesc(
                                currentUser,
                                application.getCompanyName(),
                                application.getId()
                        );

        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<String, List<ApplicationContact>> groupedCandidates = new LinkedHashMap<>();
        for (ApplicationContact candidate : candidates) {
            groupedCandidates.computeIfAbsent(contactIdentityKey(candidate), key -> new java.util.ArrayList<>())
                    .add(candidate);
        }

        return groupedCandidates.values()
                .stream()
                .map(group -> toSuggestion(group, application.getLocation()))
                .sorted(
                        Comparator.comparing(ApplicationContactSuggestionResponse::sameCityAsCurrentApplication)
                                .reversed()
                                .thenComparing(Comparator.comparingInt(ApplicationContactSuggestionResponse::usageCount).reversed())
                                .thenComparing(
                                        Comparator.comparing(ApplicationContactSuggestionResponse::primaryContact)
                                                .reversed()
                                )
                                .thenComparing(
                                        ApplicationContactSuggestionResponse::lastUsedAt,
                                        Comparator.nullsLast(Comparator.reverseOrder())
                                )
                                .thenComparing(
                                        ApplicationContactSuggestionResponse::fullName,
                                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                                )
                )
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
        actionRepository.clearTargetContact(contact);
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
        contact.setPhone(trimToNull(request.phone()));
        contact.setCity(trimToNull(request.city()));
        contact.setRoleOrTitle(trimToNull(request.roleOrTitle()));
        contact.setContactType(request.contactType());
        contact.setChannel(resolveChannel(request.channel()));
        applyConnectionState(contact, request.connectionStatus(), true);
        contact.setNotes(trimToNull(request.notes()));
        contact.setPrimaryContact(request.primaryContact());
    }

    private void applyUpdateFields(ApplicationContact contact, UpdateApplicationContactRequest request) {
        contact.setFullName(request.fullName().trim());
        contact.setEmail(trimToNull(request.email()));
        contact.setLinkedinUrl(trimToNull(request.linkedinUrl()));
        contact.setPhone(trimToNull(request.phone()));
        contact.setCity(trimToNull(request.city()));
        contact.setRoleOrTitle(trimToNull(request.roleOrTitle()));
        contact.setContactType(request.contactType());
        contact.setChannel(resolveChannel(request.channel()));
        applyConnectionState(contact, request.connectionStatus(), false);
        contact.setNotes(trimToNull(request.notes()));
        contact.setPrimaryContact(request.primaryContact());
    }

    private ApplicationContactChannel resolveChannel(ApplicationContactChannel requestedChannel) {
        return requestedChannel == null ? ApplicationContactChannel.UNKNOWN : requestedChannel;
    }

    private void applyConnectionState(
            ApplicationContact contact,
            ApplicationContactConnectionStatus requestedStatus,
            boolean creating
    ) {
        ApplicationContactConnectionStatus previousStatus = creating || contact.getConnectionStatus() == null
                ? ApplicationContactConnectionStatus.UNKNOWN
                : contact.getConnectionStatus();
        ApplicationContactConnectionStatus nextStatus = requestedStatus == null
                ? ApplicationContactConnectionStatus.UNKNOWN
                : requestedStatus;

        contact.setConnectionStatus(nextStatus);

        if (nextStatus == ApplicationContactConnectionStatus.REQUEST_PENDING
                && previousStatus != ApplicationContactConnectionStatus.REQUEST_PENDING
                && contact.getConnectionRequestedAt() == null) {
            contact.setConnectionRequestedAt(Instant.now());
        }

        if (nextStatus == ApplicationContactConnectionStatus.CONNECTED
                && previousStatus != ApplicationContactConnectionStatus.CONNECTED
                && contact.getConnectedAt() == null) {
            contact.setConnectedAt(Instant.now());
        }
    }

    private ApplicationContactSuggestionResponse toSuggestion(
            List<ApplicationContact> group,
            String currentApplicationLocation
    ) {
        ApplicationContact representative = group.stream()
                .sorted((left, right) -> {
                    boolean leftSameCity = matchesCurrentCity(left.getCity(), currentApplicationLocation);
                    boolean rightSameCity = matchesCurrentCity(right.getCity(), currentApplicationLocation);

                    if (leftSameCity != rightSameCity) {
                        return Boolean.compare(rightSameCity, leftSameCity);
                    }

                    return COMPANY_CONTACT_CANDIDATE_ORDER.compare(left, right);
                })
                .findFirst()
                .orElseThrow();

        boolean sameCityAsCurrentApplication = group.stream()
                .anyMatch(contact -> matchesCurrentCity(contact.getCity(), currentApplicationLocation));
        Instant lastUsedAt = group.stream()
                .map(ApplicationContact::getUpdatedAt)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(representative.getUpdatedAt());

        return new ApplicationContactSuggestionResponse(
                representative.getId(),
                representative.getApplication().getId(),
                representative.getFullName(),
                representative.getEmail(),
                representative.getLinkedinUrl(),
                representative.getPhone(),
                representative.getCity(),
                representative.getRoleOrTitle(),
                representative.getContactType(),
                representative.getChannel(),
                representative.getConnectionStatus(),
                representative.getConnectionRequestedAt(),
                representative.getConnectedAt(),
                representative.getNotes(),
                representative.isPrimaryContact(),
                representative.getApplication().getJobTitle(),
                representative.getApplication().getLocation(),
                representative.getApplication().getApplicationDate(),
                group.size(),
                sameCityAsCurrentApplication,
                lastUsedAt
        );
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

    private boolean matchesCurrentCity(String contactCity, String applicationLocation) {
        String normalizedContactCity = normalizeText(contactCity);
        String normalizedApplicationLocation = normalizeText(applicationLocation);

        if (normalizedContactCity == null || normalizedApplicationLocation == null) {
            return false;
        }

        return normalizedApplicationLocation.equals(normalizedContactCity)
                || normalizedApplicationLocation.contains(normalizedContactCity)
                || normalizedContactCity.contains(normalizedApplicationLocation);
    }

    private String contactIdentityKey(ApplicationContact contact) {
        if (contact.getLinkedinUrl() != null) {
            return "LINKEDIN:" + normalizeText(contact.getLinkedinUrl());
        }

        if (contact.getEmail() != null) {
            return "EMAIL:" + normalizeText(contact.getEmail());
        }

        return "NAME:"
                + normalizeText(contact.getFullName())
                + "|ROLE:"
                + normalizeText(contact.getRoleOrTitle())
                + "|CITY:"
                + normalizeText(contact.getCity());
    }

    private String normalizeText(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }

        String normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("[^\\p{Alnum}]+", " ")
                .trim()
                .toLowerCase(java.util.Locale.ROOT);

        return normalized.isBlank() ? null : normalized;
    }
}
