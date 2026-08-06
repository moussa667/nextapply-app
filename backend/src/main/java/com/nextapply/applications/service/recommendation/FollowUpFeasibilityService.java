package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationChannel;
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
                .filter(contact -> hasLinkedin(contact) || hasEmail(contact))
                .sorted((left, right) -> Boolean.compare(hasLinkedin(right), hasLinkedin(left)))
                .findFirst()
                .orElse(null);

        boolean hasStoredContacts = !contacts.isEmpty();
        boolean hasEmailContact = formalFollowUpContact != null;
        boolean hasLinkedinContact = contacts.stream().anyMatch(this::hasLinkedin);
        boolean hasKnownRecruiterEmail = application != null && application.isRecruiterEmailKnown();
        boolean hasKnownRecruiterLinkedin = application != null && application.isRecruiterLinkedinKnown();
        boolean hasAnyDirectContactSignal = application != null
                && (
                application.isHasDirectContact()
                        || hasStoredContacts
                        || hasKnownRecruiterEmail
                        || hasKnownRecruiterLinkedin
        );
        ApplicationChannel applicationChannel = application == null
                ? ApplicationChannel.UNKNOWN
                : (application.getApplicationChannel() == null ? ApplicationChannel.UNKNOWN : application.getApplicationChannel());

        FollowUpFeasibility feasibility = resolveFeasibility(
                applicationChannel,
                hasKnownRecruiterEmail || hasEmailContact,
                hasKnownRecruiterLinkedin || hasLinkedinContact,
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
                formalFollowUpContact,
                nudgeContact,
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

    private boolean hasEmail(ApplicationContact contact) {
        return contact.getEmail() != null && !contact.getEmail().isBlank();
    }

    private boolean hasLinkedin(ApplicationContact contact) {
        return contact.getLinkedinUrl() != null && !contact.getLinkedinUrl().isBlank();
    }
}
