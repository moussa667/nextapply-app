package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationContactChannel;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.repository.ApplicationContactRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FollowUpFeasibilityService {

    private final ApplicationContactRepository contactRepository;

    public FollowUpFeasibilityContext resolve(Application application) {
        List<ApplicationContact> contacts = resolveContacts(application);
        ApplicationContact formalFollowUpContact = contacts.stream()
                .filter(this::hasEmail)
                .findFirst()
                .orElse(null);
        ApplicationContact nudgeContact = contacts.stream()
                .filter(this::supportsDirectNudge)
                .sorted((left, right) -> Boolean.compare(hasReachableLinkedin(left), hasReachableLinkedin(right)) * -1)
                .findFirst()
                .orElse(null);
        ApplicationContact connectionRequestContact = contacts.stream()
                .filter(this::needsLinkedinConnectionRequest)
                .findFirst()
                .orElse(null);

        boolean hasStoredContacts = !contacts.isEmpty();
        boolean hasEmailContact = formalFollowUpContact != null;
        boolean hasLinkedinContact = contacts.stream().anyMatch(this::hasLinkedin);
        boolean hasReachableLinkedinContact = contacts.stream().anyMatch(this::hasReachableLinkedin);
        boolean hasPendingLinkedinConnection = contacts.stream().anyMatch(this::hasPendingConnection);
        boolean hasKnownRecruiterEmail = application != null && application.isRecruiterEmailKnown();
        boolean hasKnownRecruiterLinkedin = application != null
                && (application.isRecruiterLinkedinKnown()
                || application.getApplicationChannel() == ApplicationChannel.LINKEDIN_DIRECT_MESSAGE);
        boolean hasAnyDirectContactSignal = application != null
                && (
                application.isHasDirectContact()
                        || hasStoredContacts
                        || hasKnownRecruiterEmail
                        || hasKnownRecruiterLinkedin
                        || application.getApplicationChannel() == ApplicationChannel.DIRECT_EMAIL
        );
        ApplicationChannel applicationChannel = application == null
                ? ApplicationChannel.UNKNOWN
                : (application.getApplicationChannel() == null ? ApplicationChannel.UNKNOWN : application.getApplicationChannel());

        FollowUpFeasibility feasibility = resolveFeasibility(
                applicationChannel,
                hasKnownRecruiterEmail || hasEmailContact,
                hasKnownRecruiterLinkedin || hasReachableLinkedinContact,
                hasAnyDirectContactSignal
        );

        return new FollowUpFeasibilityContext(
                applicationChannel,
                feasibility,
                hasStoredContacts,
                hasAnyDirectContactSignal,
                hasKnownRecruiterEmail,
                hasKnownRecruiterLinkedin,
                hasEmailContact,
                hasLinkedinContact,
                hasReachableLinkedinContact,
                hasPendingLinkedinConnection,
                formalFollowUpContact,
                nudgeContact,
                connectionRequestContact,
                contacts
        );
    }

    private FollowUpFeasibility resolveFeasibility(
            ApplicationChannel applicationChannel,
            boolean recruiterEmailKnown,
            boolean recruiterLinkedinKnown,
            boolean hasAnyDirectContactSignal
    ) {
        if (recruiterEmailKnown || applicationChannel == ApplicationChannel.DIRECT_EMAIL) {
            return FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE;
        }

        if (applicationChannel == ApplicationChannel.LINKEDIN_DIRECT_MESSAGE) {
            return hasAnyDirectContactSignal
                    ? FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
                    : FollowUpFeasibility.UNKNOWN;
        }

        if (applicationChannel == ApplicationChannel.LINKEDIN_EASY_APPLY) {
            return hasAnyDirectContactSignal || recruiterLinkedinKnown
                    ? FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
                    : FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL;
        }

        if (applicationChannel.isPortalLike()) {
            return hasAnyDirectContactSignal
                    ? FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
                    : FollowUpFeasibility.PORTAL_ONLY;
        }

        if (applicationChannel == ApplicationChannel.REFERRAL || applicationChannel == ApplicationChannel.RECRUITER_OUTREACH) {
            return hasAnyDirectContactSignal
                    ? FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
                    : FollowUpFeasibility.UNKNOWN;
        }

        if (applicationChannel == ApplicationChannel.OTHER || applicationChannel == ApplicationChannel.UNKNOWN) {
            return hasAnyDirectContactSignal
                    ? FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
                    : FollowUpFeasibility.UNKNOWN;
        }

        return FollowUpFeasibility.UNKNOWN;
    }

    private List<ApplicationContact> resolveContacts(Application application) {
        if (application == null || application.getId() == null) {
            return List.of();
        }

        return contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application);
    }

    // A contact is reachable via a channel either because the exact detail is on file (email
    // address / LinkedIn URL) or because the user explicitly told us that channel works for
    // this contact, even without the exact detail yet. The exact detail can be completed later
    // (see "Ajouter plus de details" in the contact form) without blocking the engine.
    private boolean hasEmail(ApplicationContact contact) {
        boolean hasExactEmail = contact.getEmail() != null && !contact.getEmail().isBlank();
        return hasExactEmail || contact.getChannel() == ApplicationContactChannel.EMAIL;
    }

    private boolean hasLinkedin(ApplicationContact contact) {
        boolean hasExactUrl = contact.getLinkedinUrl() != null && !contact.getLinkedinUrl().isBlank();
        return hasExactUrl || contact.getChannel() == ApplicationContactChannel.LINKEDIN;
    }

    private boolean hasReachableLinkedin(ApplicationContact contact) {
        if (!hasLinkedin(contact)) {
            return false;
        }

        ApplicationContactConnectionStatus status = contact.getConnectionStatus();
        return status == null
                || status == ApplicationContactConnectionStatus.UNKNOWN
                || status == ApplicationContactConnectionStatus.CONNECTED;
    }

    private boolean hasPendingConnection(ApplicationContact contact) {
        return hasLinkedin(contact) && contact.getConnectionStatus() == ApplicationContactConnectionStatus.REQUEST_PENDING;
    }

    private boolean needsLinkedinConnectionRequest(ApplicationContact contact) {
        return hasLinkedin(contact) && contact.getConnectionStatus() == ApplicationContactConnectionStatus.NOT_CONNECTED;
    }

    private boolean supportsDirectNudge(ApplicationContact contact) {
        return hasEmail(contact) || hasReachableLinkedin(contact);
    }
}
