package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationContactChannel;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.repository.ApplicationContactRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FollowUpFeasibilityServiceTest {

    @Mock
    private ApplicationContactRepository contactRepository;

    private FollowUpFeasibilityService feasibilityService;

    @BeforeEach
    void setUp() {
        feasibilityService = new FollowUpFeasibilityService(contactRepository);
    }

    @Test
    void linkedinChannelWithoutUrlIsTreatedAsReachable() {
        Application application = baseApplication(ApplicationChannel.LINKEDIN_EASY_APPLY);
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setChannel(ApplicationContactChannel.LINKEDIN);
        contact.setConnectionStatus(ApplicationContactConnectionStatus.CONNECTED);
        // Deliberately no linkedinUrl set - the user only said "I can reach them on LinkedIn".

        when(contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application))
                .thenReturn(List.of(contact));

        FollowUpFeasibilityContext context = feasibilityService.resolve(application);

        assertTrue(context.hasReachableLinkedinContact());
        assertNotNull(context.nudgeContact());
    }

    @Test
    void notConnectedLinkedinChannelWithoutUrlYieldsConnectionRequestContact() {
        Application application = baseApplication(ApplicationChannel.LINKEDIN_EASY_APPLY);
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setChannel(ApplicationContactChannel.LINKEDIN);
        contact.setConnectionStatus(ApplicationContactConnectionStatus.NOT_CONNECTED);

        when(contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application))
                .thenReturn(List.of(contact));

        FollowUpFeasibilityContext context = feasibilityService.resolve(application);

        assertNotNull(context.connectionRequestContact());
        assertFalse(context.hasReachableLinkedinContact());
    }

    @Test
    void pendingLinkedinConnectionWithoutUrlIsDetected() {
        Application application = baseApplication(ApplicationChannel.LINKEDIN_EASY_APPLY);
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setChannel(ApplicationContactChannel.LINKEDIN);
        contact.setConnectionStatus(ApplicationContactConnectionStatus.REQUEST_PENDING);

        when(contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application))
                .thenReturn(List.of(contact));

        FollowUpFeasibilityContext context = feasibilityService.resolve(application);

        assertTrue(context.hasPendingLinkedinConnection());
        assertNull(context.connectionRequestContact());
    }

    @Test
    void emailChannelWithoutExactAddressIsTreatedAsReachableForFormalFollowUp() {
        Application application = baseApplication(ApplicationChannel.COMPANY_WEBSITE);
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setChannel(ApplicationContactChannel.EMAIL);
        // Deliberately no email set.

        when(contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application))
                .thenReturn(List.of(contact));

        FollowUpFeasibilityContext context = feasibilityService.resolve(application);

        assertTrue(context.hasEmailContact());
        assertNotNull(context.formalFollowUpContact());
    }

    @Test
    void unknownChannelContactDoesNotUnlockAnyDirectFollowUp() {
        Application application = baseApplication(ApplicationChannel.COMPANY_WEBSITE);
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setChannel(ApplicationContactChannel.UNKNOWN);

        when(contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application))
                .thenReturn(List.of(contact));

        FollowUpFeasibilityContext context = feasibilityService.resolve(application);

        assertFalse(context.hasEmailContact());
        assertFalse(context.hasReachableLinkedinContact());
        assertTrue(context.hasStoredContacts());
        assertTrue(context.shouldFindContactFirst());
    }

    private Application baseApplication(ApplicationChannel channel) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setApplicationChannel(channel);
        application.setRecruiterEmailKnown(false);
        application.setRecruiterLinkedinKnown(false);
        application.setHasDirectContact(false);
        return application;
    }
}
