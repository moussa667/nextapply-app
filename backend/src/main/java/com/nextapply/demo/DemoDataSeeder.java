package com.nextapply.demo;

import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.entity.ApplicationStatusHistory;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderStatus;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ActionReminderRepository;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final String DEMO_PASSWORD = "demo12345";
    private static final String PRIMARY_DEMO_EMAIL = "demo@nextapply.app";
    private static final String SECONDARY_DEMO_EMAIL = "showcase@nextapply.app";

    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final ApplicationContactRepository contactRepository;
    private final ApplicationActionRepository actionRepository;
    private final ActionReminderRepository reminderRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final ActionSyncService actionSyncService;
    private final ActionReminderService actionReminderService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmailIgnoreCase(PRIMARY_DEMO_EMAIL)) {
            log.info("Demo seed skipped because {} already exists.", PRIMARY_DEMO_EMAIL);
            return;
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        User demoUser = createUser(PRIMARY_DEMO_EMAIL, "Demo", "Candidate");
        User showcaseUser = createUser(SECONDARY_DEMO_EMAIL, "Showcase", "Candidate");

        createCustomTemplates(demoUser);
        createCustomTemplates(showcaseUser);

        List<Application> allSeededApplications = new ArrayList<>();
        List<Application> demoApplications = seedPrimaryDemoPortfolio(demoUser, today);
        List<Application> showcaseApplications = seedSecondaryDemoPortfolio(showcaseUser, today);
        allSeededApplications.addAll(demoApplications);
        allSeededApplications.addAll(showcaseApplications);

        ApplicationAction unreadAction1 = requiredPendingAction(findByCompanyName(demoApplications, "Northbridge Bank"), ApplicationActionType.FOLLOW_UP_1);
        ApplicationAction unreadAction2 = requiredPendingAction(findByCompanyName(demoApplications, "Finverse"), ApplicationActionType.FOLLOW_UP_2);
        ApplicationAction unreadAction3 = requiredPendingAction(findByCompanyName(demoApplications, "Octave Studio"), ApplicationActionType.NUDGE);

        stabilizeReminderState(
                allSeededApplications,
                Set.of(unreadAction1.getId(), unreadAction2.getId(), unreadAction3.getId())
        );

        log.info(
                "Demo seed ready with accounts {} / {} and {} / {}.",
                PRIMARY_DEMO_EMAIL,
                DEMO_PASSWORD,
                SECONDARY_DEMO_EMAIL,
                DEMO_PASSWORD
        );
    }

    private List<Application> seedPrimaryDemoPortfolio(User user, LocalDate today) {
        List<Application> applications = new ArrayList<>();

        applications.add(createApplication(user, new ApplicationSeed(
                "Intelligenticap",
                "Fullstack Developer",
                subtractWorkingDays(today, 6),
                "LinkedIn",
                "Paris",
                "STARTUP",
                ApplicationStatus.APPLIED,
                false,
                false,
                "Strong fit, recruiter identified.",
                "Applied from a curated shortlist.",
                null,
                List.of(new ContactSeed(
                        "Sonia Martin",
                        null,
                        "https://www.linkedin.com/in/sonia-martin-demo",
                        "Talent Partner",
                        ApplicationContactType.RECRUITER,
                        true,
                        "Primary contact for a light nudge."
                ))
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Northbridge Bank",
                "Backend Java Engineer",
                subtractWorkingDays(today, 5),
                "Company website",
                "Lyon",
                "BANK_INSURANCE",
                ApplicationStatus.APPLIED,
                false,
                false,
                "Formal follow-up should be due today.",
                "Applied after a networking intro.",
                null,
                List.of(new ContactSeed(
                        "Camille Robert",
                        "camille.robert@northbridge.test",
                        null,
                        "Recruiter",
                        ApplicationContactType.RECRUITER,
                        true,
                        "Email contact available."
                ))
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Octave Studio",
                "Product Engineer",
                subtractWorkingDays(today, 2),
                "Referral",
                "Remote",
                "STARTUP",
                ApplicationStatus.APPLIED,
                false,
                false,
                "A contact exists, so a nudge should be visible before the formal follow-up.",
                "Referral from a previous teammate.",
                null,
                List.of(new ContactSeed(
                        "Nora Bennett",
                        null,
                        "https://www.linkedin.com/in/nora-bennett-demo",
                        "Founding PM",
                        ApplicationContactType.HIRING_MANAGER,
                        true,
                        "Warm intro path."
                ))
        )));

        Application scaleOps = createApplication(user, new ApplicationSeed(
                "ScaleOps",
                "Senior Platform Engineer",
                subtractWorkingDays(today, 10),
                "LinkedIn",
                "Remote",
                "ESN",
                ApplicationStatus.NO_RESPONSE,
                false,
                false,
                "Follow-up 2 should be generated from a completed follow-up 1.",
                "No answer after the first pass.",
                "Moved to no response after a week.",
                List.of(new ContactSeed(
                        "Thomas Morel",
                        "thomas.morel@scaleops.test",
                        null,
                        "Engineering Manager",
                        ApplicationContactType.HIRING_MANAGER,
                        true,
                        "Direct hiring manager contact."
                ))
        ));
        applications.add(scaleOps);
        completeFollowUp1Retroactively(scaleOps, subtractWorkingDays(today, 5), "Demo setup: first follow-up already sent.");

        Application finverse = createApplication(user, new ApplicationSeed(
                "Finverse",
                "Data Engineer",
                subtractWorkingDays(today, 12),
                "Welcome to the Jungle",
                "Paris",
                "BANK_INSURANCE",
                ApplicationStatus.NO_RESPONSE,
                false,
                false,
                "Second formal follow-up is now overdue.",
                "Waiting on a final response.",
                "Still no answer after a first follow-up.",
                List.of(new ContactSeed(
                        "Iris Laurent",
                        "iris.laurent@finverse.test",
                        null,
                        "HR Business Partner",
                        ApplicationContactType.HR,
                        true,
                        "HR follow-up route."
                ))
        ));
        applications.add(finverse);
        completeFollowUp1Retroactively(finverse, subtractWorkingDays(today, 6), "Demo setup: first follow-up closed last week.");

        applications.add(createApplication(user, new ApplicationSeed(
                "Helio Labs",
                "ML Engineer",
                subtractWorkingDays(today, 4),
                "Email",
                "Casablanca",
                "STARTUP",
                ApplicationStatus.APPLIED,
                true,
                false,
                "Deliberately blocked by doNotFollowUp.",
                "Interesting company, but paused intentionally.",
                null,
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Marble Health",
                "Frontend Engineer",
                subtractWorkingDays(today, 8),
                "LinkedIn",
                "Remote",
                "LARGE_COMPANY",
                ApplicationStatus.INTERVIEW,
                false,
                false,
                "Interview planned next week.",
                "Interview loop already started.",
                "Interview booked with the product team.",
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "BlueCart",
                "Analytics Engineer",
                subtractWorkingDays(today, 7),
                "Referral",
                "Bordeaux",
                "PME",
                ApplicationStatus.TECHNICAL_TEST,
                false,
                false,
                "Technical exercise received.",
                "Take-home case in progress.",
                "Technical test shared by the team.",
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Orbit AI",
                "Software Engineer",
                subtractWorkingDays(today, 9),
                "Company website",
                "Remote",
                "STARTUP",
                ApplicationStatus.REJECTED,
                false,
                false,
                "Closed after a polite rejection.",
                "Useful for showing a realistic closed lane.",
                "Rejected after CV review.",
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Atelier Cloud",
                "Founding Engineer",
                subtractWorkingDays(today, 11),
                "Referral",
                "Paris",
                "STARTUP",
                ApplicationStatus.HIRED,
                false,
                false,
                "Positive final outcome for demo credibility.",
                "Offer accepted.",
                "Offer accepted and process closed.",
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Nova Commerce",
                "Growth Engineer",
                subtractWorkingDays(today, 6),
                "LinkedIn",
                "Remote",
                "PME",
                ApplicationStatus.APPLIED,
                false,
                true,
                "Archived lane to populate the archive section.",
                "Paused while focusing on stronger leads.",
                null,
                List.of()
        )));

        applications.add(createApplication(user, new ApplicationSeed(
                "Pixel Harbor",
                "Mobile Engineer",
                subtractWorkingDays(today, 1),
                "Company website",
                "Marseille",
                "OTHER",
                ApplicationStatus.APPLIED,
                false,
                false,
                "Future follow-up with no contact yet.",
                "Fresh application from this week.",
                null,
                List.of()
        )));

        return applications;
    }

    private List<Application> seedSecondaryDemoPortfolio(User user, LocalDate today) {
        return List.of(
                createApplication(user, new ApplicationSeed(
                        "Arclight",
                        "Product Designer",
                        subtractWorkingDays(today, 4),
                        "LinkedIn",
                        "Remote",
                        "STARTUP",
                        ApplicationStatus.APPLIED,
                        false,
                        false,
                        "Compact second account with a due follow-up.",
                        "Good visual contrast for a second login.",
                        null,
                        List.of(new ContactSeed(
                                "Lea Simon",
                                "lea.simon@arclight.test",
                                null,
                                "Talent Lead",
                                ApplicationContactType.RECRUITER,
                                true,
                                "Fast follow-up lane."
                        ))
                )),
                createApplication(user, new ApplicationSeed(
                        "Cedar Labs",
                        "UX Researcher",
                        subtractWorkingDays(today, 2),
                        "Referral",
                        "Paris",
                        "PME",
                        ApplicationStatus.APPLIED,
                        false,
                        false,
                        "Expected to show a nudge instead of a formal follow-up.",
                        "Warm introduction from a former colleague.",
                        null,
                        List.of(new ContactSeed(
                                "Paul Garnier",
                                null,
                                "https://www.linkedin.com/in/paul-garnier-demo",
                                "Lead Researcher",
                                ApplicationContactType.HIRING_MANAGER,
                                true,
                                "Referral contact."
                        ))
                )),
                createApplication(user, new ApplicationSeed(
                        "Lumen Bank",
                        "Operations Analyst",
                        subtractWorkingDays(today, 8),
                        "Company website",
                        "Rabat",
                        "BANK_INSURANCE",
                        ApplicationStatus.INTERVIEW,
                        false,
                        false,
                        "Second account also contains a blocked lane.",
                        "Interview already scheduled.",
                        "Interview scheduled with operations team.",
                        List.of()
                )),
                createApplication(user, new ApplicationSeed(
                        "Neos Retail",
                        "CRM Specialist",
                        subtractWorkingDays(today, 5),
                        "Email",
                        "Casablanca",
                        "OTHER",
                        ApplicationStatus.APPLIED,
                        false,
                        true,
                        "Archived example for the second account.",
                        "Archived after reprioritizing.",
                        null,
                        List.of()
                ))
        );
    }

    private User createUser(String email, String firstName, String lastName) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private void createCustomTemplates(User user) {
        messageTemplateRepository.save(buildTemplate(
                user,
                "Demo follow-up email - concise",
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                "Quick follow-up - {{jobTitle}} / {{companyName}}",
                "{{contactGreeting}},\n\nI am following up on my application for {{jobTitle}} at {{companyName}}. "
                        + "Happy to share more context or availability if the search is still active.\n\n"
                        + "Best,\n{{userFullName}}",
                1
        ));

        messageTemplateRepository.save(buildTemplate(
                user,
                "Demo LinkedIn nudge - warm",
                ApplicationActionType.NUDGE,
                ApplicationActionChannel.LINKEDIN,
                null,
                "Hi {{contactFirstName}}, I wanted to follow up on the {{jobTitle}} role at {{companyName}}. "
                        + "If the process is still open, I would be glad to exchange briefly. Thanks, {{userFirstName}}.",
                2
        ));
    }

    private MessageTemplate buildTemplate(
            User user,
            String name,
            ApplicationActionType actionType,
            ApplicationActionChannel channel,
            String subject,
            String body,
            int displayOrder
    ) {
        MessageTemplate template = new MessageTemplate();
        template.setUser(user);
        template.setName(name);
        template.setActionType(actionType);
        template.setChannel(channel);
        template.setSubjectTemplate(subject);
        template.setBodyTemplate(body);
        template.setDisplayOrder(displayOrder);
        template.setSystemTemplate(false);
        template.setActive(true);
        return template;
    }

    private Application createApplication(User user, ApplicationSeed seed) {
        Application application = new Application();
        application.setUser(user);
        application.setCompanyName(seed.companyName());
        application.setJobTitle(seed.jobTitle());
        application.setApplicationDate(seed.applicationDate());
        application.setApplicationTime(LocalTime.NOON);
        application.setEffectiveApplicationDate(seed.applicationDate());
        application.setChannel(seed.channel());
        application.setLocation(seed.location());
        application.setCompanyType(seed.companyType());
        application.setJobUrl("https://demo.nextapply.app/" + slugify(seed.companyName()) + "/" + slugify(seed.jobTitle()));
        application.setNotes(seed.notes());
        application.setCurrentStatus(seed.currentStatus());
        application.setDoNotFollowUp(seed.doNotFollowUp());
        application.setArchived(seed.archived());
        Application savedApplication = applicationRepository.saveAndFlush(application);

        createStatusHistory(
                savedApplication,
                null,
                ApplicationStatus.APPLIED,
                user,
                seed.initialHistoryNote()
        );

        if (seed.currentStatus() != ApplicationStatus.APPLIED) {
            createStatusHistory(
                    savedApplication,
                    ApplicationStatus.APPLIED,
                    seed.currentStatus(),
                    user,
                    seed.statusHistoryNote()
            );
        }

        seed.contacts().forEach(contact -> createContact(savedApplication, contact));
        actionSyncService.syncApplication(savedApplication);
        return savedApplication;
    }

    private void createStatusHistory(
            Application application,
            ApplicationStatus previousStatus,
            ApplicationStatus newStatus,
            User changedBy,
            String note
    ) {
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(application);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedByUser(changedBy);
        history.setNote(note);
        statusHistoryRepository.save(history);
    }

    private void createContact(Application application, ContactSeed seed) {
        ApplicationContact contact = new ApplicationContact();
        contact.setApplication(application);
        contact.setFullName(seed.fullName());
        contact.setEmail(seed.email());
        contact.setLinkedinUrl(seed.linkedinUrl());
        contact.setRoleOrTitle(seed.roleOrTitle());
        contact.setContactType(seed.contactType());
        contact.setPrimaryContact(seed.primary());
        contact.setNotes(seed.notes());
        contactRepository.save(contact);
    }

    private void completeFollowUp1Retroactively(Application application, LocalDate completedOn, String note) {
        ApplicationAction followUp1 = requiredPendingAction(application, ApplicationActionType.FOLLOW_UP_1);
        followUp1.setStatus(ApplicationActionStatus.DONE);
        followUp1.setCompletedAt(completedOn.atTime(10, 0).toInstant(ZoneOffset.UTC));
        followUp1.setSkippedAt(null);
        followUp1.setCanceledAt(null);
        followUp1.setCanceledByRule(false);
        followUp1.setReasoningSummary(note);
        actionRepository.saveAndFlush(followUp1);
        actionReminderService.cancelActiveReminders(followUp1, "Demo seed marks this action as already completed.");
        actionSyncService.syncApplication(application);
    }

    private void stabilizeReminderState(List<Application> applications, Set<UUID> unreadActionIds) {
        Instant now = Instant.now();

        for (Application application : applications) {
            List<ApplicationAction> actions = actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application);

            for (ApplicationAction action : actions) {
                List<ActionReminder> reminders = reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action);
                if (reminders.isEmpty()) {
                    continue;
                }

                for (ActionReminder reminder : reminders) {
                    if (reminder.getScheduledFor().isAfter(now)) {
                        continue;
                    }

                    reminder.setStatus(ActionReminderStatus.SENT);
                    reminder.setSentAt(reminder.getScheduledFor());
                    reminder.setFailureReason(null);

                    if (reminder.getChannel() == ActionReminderChannel.IN_APP) {
                        reminder.setReadAt(now);
                    }
                }

                if (unreadActionIds.contains(action.getId())) {
                    reminders.stream()
                            .filter(reminder -> reminder.getChannel() == ActionReminderChannel.IN_APP)
                            .filter(reminder -> !reminder.getScheduledFor().isAfter(now))
                            .max(Comparator.comparing(ActionReminder::getScheduledFor))
                            .ifPresent(reminder -> reminder.setReadAt(null));
                }

                reminderRepository.saveAll(reminders);
            }
        }
    }

    private ApplicationAction requiredPendingAction(Application application, ApplicationActionType actionType) {
        return actionRepository.findFirstByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        actionType,
                        ApplicationActionStatus.PENDING
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Expected pending action " + actionType + " for " + application.getCompanyName()
                ));
    }

    private Application findByCompanyName(List<Application> applications, String companyName) {
        return applications.stream()
                .filter(application -> companyName.equals(application.getCompanyName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing seeded application for " + companyName));
    }

    private LocalDate subtractWorkingDays(LocalDate date, int workingDays) {
        LocalDate candidate = date;
        int removed = 0;

        while (removed < workingDays) {
            candidate = candidate.minusDays(1);
            if (candidate.getDayOfWeek().getValue() < 6) {
                removed++;
            }
        }

        return candidate;
    }

    private String slugify(String value) {
        return value.toLowerCase()
                .replace("&", "and")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    private record ApplicationSeed(
            String companyName,
            String jobTitle,
            LocalDate applicationDate,
            String channel,
            String location,
            String companyType,
            ApplicationStatus currentStatus,
            boolean doNotFollowUp,
            boolean archived,
            String notes,
            String initialHistoryNote,
            String statusHistoryNote,
            List<ContactSeed> contacts
    ) {
    }

    private record ContactSeed(
            String fullName,
            String email,
            String linkedinUrl,
            String roleOrTitle,
            ApplicationContactType contactType,
            boolean primary,
            String notes
    ) {
    }
}
