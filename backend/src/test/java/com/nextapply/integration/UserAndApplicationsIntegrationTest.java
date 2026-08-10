package com.nextapply.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.nextapply.applications.dto.ActionsBoardResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.ApplicationActionPlanResponse;
import com.nextapply.applications.dto.ApplicationContactResponse;
import com.nextapply.applications.dto.ApplicationContactSuggestionResponse;
import com.nextapply.applications.dto.ApplicationDetailResponse;
import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.dto.ApplicationStatusHistoryResponse;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.dto.DashboardSummaryResponse;
import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.service.AuthNotificationService;
import com.nextapply.support.AbstractIntegrationTest;
import com.nextapply.users.dto.CurrentUserResponse;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class UserAndApplicationsIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private AuthNotificationService authNotificationService;

    @BeforeEach
    void resetNotificationMock() {
        reset(authNotificationService);
    }

    @Test
    void userProfileEndpointsSupportReadUpdateAndPasswordChange() throws Exception {
        String email = uniqueEmail("user-flow");
        String password = "demo-pass-123";
        AuthResponse auth = registerUser(email, password);
        reset(authNotificationService);

        MvcResult meResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/users/me")
                                .header("Authorization", bearer(auth.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        CurrentUserResponse currentUser = read(meResult, CurrentUserResponse.class);
        assertEquals(email, currentUser.email());

        String nextEmail = uniqueEmail("user-flow-updated");
        MvcResult updateResult = mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/users/me")
                                .header("Authorization", bearer(auth.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                                        "firstName", "Moussa",
                                        "lastName", "Updated",
                                        "email", nextEmail.toUpperCase()
                                )))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(nextEmail))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andReturn();

        CurrentUserResponse updatedUser = read(updateResult, CurrentUserResponse.class);
        assertEquals("Updated", updatedUser.lastName());

        ArgumentCaptor<String> verificationTokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(authNotificationService).sendEmailVerification(any(User.class), verificationTokenCaptor.capture());
        assertFalse(verificationTokenCaptor.getValue().isBlank());

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/users/me/change-password")
                                .header("Authorization", bearer(auth.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                                        "currentPassword", "wrong-password",
                                        "newPassword", "next-pass-456",
                                        "confirmPassword", "next-pass-456"
                                )))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    void accountDeletionRemovesTheUserAndAllOwnedData() throws Exception {
        String email = uniqueEmail("delete-flow");
        AuthResponse auth = registerUser(email, "demo-pass-123");
        reset(authNotificationService);
        LocalDate applicationDate = subtractWorkingDays(LocalDate.now(), 7);

        MvcResult createApplicationResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications")
                                .header("Authorization", bearer(auth.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("companyName", "Delete Me Inc"),
                                        Map.entry("jobTitle", "Backend Engineer"),
                                        Map.entry("applicationDate", applicationDate.toString()),
                                        Map.entry("applicationTime", "10:00"),
                                        Map.entry("channel", "LinkedIn"),
                                        Map.entry("location", "Casablanca"),
                                        Map.entry("companyType", "STARTUP"),
                                        Map.entry("jobUrl", "https://example.com/jobs/backend-engineer"),
                                        Map.entry("notes", "Cleanup coverage."),
                                        Map.entry("doNotFollowUp", false)
                                )))
                )
                .andExpect(status().isCreated())
                .andReturn();

        ApplicationDetailResponse application = read(createApplicationResult, ApplicationDetailResponse.class);

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications/" + application.id() + "/contacts")
                                .header("Authorization", bearer(auth.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "fullName", "Maya Recruiter",
                                        "email", "maya.recruiter@example.com",
                                        "linkedinUrl", "https://linkedin.com/in/maya-recruiter",
                                        "roleOrTitle", "Talent Partner",
                                        "contactType", "RECRUITER",
                                        "notes", "Primary contact for deletion coverage.",
                                        "primaryContact", true
                                )))
                )
                .andExpect(status().isCreated());

        UUID userId = auth.user().id();

        assertEquals(1L, countRows("select count(*) from users where id = ?", userId));
        assertTrue(countRows("select count(*) from refresh_tokens where user_id = ?", userId) > 0);
        assertTrue(countRows("select count(*) from email_verification_tokens where user_id = ?", userId) > 0);
        assertTrue(countRows("select count(*) from applications where user_id = ?", userId) > 0);
        assertTrue(countRows("select count(*) from application_status_history where changed_by_user_id = ?", userId) > 0);
        assertTrue(countRows(
                "select count(*) from application_contacts c join applications a on a.id = c.application_id where a.user_id = ?",
                userId
        ) > 0);
        assertTrue(countRows(
                "select count(*) from application_actions aa join applications a on a.id = aa.application_id where a.user_id = ?",
                userId
        ) > 0);
        assertTrue(countRows(
                "select count(*) from action_reminders ar " +
                        "join application_actions aa on aa.id = ar.action_id " +
                        "join applications a on a.id = aa.application_id " +
                        "where a.user_id = ?",
                userId
        ) > 0);

        mockMvc.perform(
                        MockMvcRequestBuilders.delete("/api/v1/users/me")
                                .header("Authorization", bearer(auth.accessToken()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(0L, countRows("select count(*) from users where id = ?", userId));
        assertEquals(0L, countRows("select count(*) from refresh_tokens where user_id = ?", userId));
        assertEquals(0L, countRows("select count(*) from email_verification_tokens where user_id = ?", userId));
        assertEquals(0L, countRows("select count(*) from applications where user_id = ?", userId));
        assertEquals(0L, countRows("select count(*) from application_status_history where changed_by_user_id = ?", userId));
        assertEquals(0L, countRows(
                "select count(*) from application_contacts c join applications a on a.id = c.application_id where a.user_id = ?",
                userId
        ));
        assertEquals(0L, countRows(
                "select count(*) from application_actions aa join applications a on a.id = aa.application_id where a.user_id = ?",
                userId
        ));
        assertEquals(0L, countRows(
                "select count(*) from action_reminders ar " +
                        "join application_actions aa on aa.id = ar.action_id " +
                        "join applications a on a.id = aa.application_id " +
                        "where a.user_id = ?",
                userId
        ));
    }

    @Test
    void rejectedApplicationIsAutomaticallyMovedOutOfTheActivePipeline() throws Exception {
        String email = uniqueEmail("rejected-archive-flow");
        AuthResponse owner = registerUser(email, "demo-pass-123");
        reset(authNotificationService);
        LocalDate applicationDate = subtractWorkingDays(LocalDate.now(), 6);

        MvcResult createApplicationResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("companyName", "Intelligenticap"),
                                        Map.entry("jobTitle", "Fullstack Developer"),
                                        Map.entry("applicationDate", applicationDate.toString()),
                                        Map.entry("applicationTime", "10:00"),
                                        Map.entry("channel", "LinkedIn"),
                                        Map.entry("location", "Casablanca"),
                                        Map.entry("companyType", "STARTUP"),
                                        Map.entry("jobUrl", "https://example.com/jobs/fullstack"),
                                        Map.entry("notes", "Waiting for feedback."),
                                        Map.entry("doNotFollowUp", false)
                                )))
                )
                .andExpect(status().isCreated())
                .andReturn();

        ApplicationDetailResponse application = read(createApplicationResult, ApplicationDetailResponse.class);

        mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/applications/" + application.id() + "/status")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "status", "REJECTED",
                                        "note", "Rejection email received."
                                )))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStatus").value("REJECTED"))
                .andExpect(jsonPath("$.archived").value(true));

        MvcResult activeListResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationSummaryResponse> activeApplications = readList(
                activeListResult,
                new TypeReference<>() {
                }
        );
        assertTrue(activeApplications.isEmpty());

        MvcResult archivedListResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications")
                                .header("Authorization", bearer(owner.accessToken()))
                                .param("archived", "true")
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationSummaryResponse> archivedApplications = readList(
                archivedListResult,
                new TypeReference<>() {
                }
        );
        assertEquals(1, archivedApplications.size());
        assertEquals("REJECTED", archivedApplications.getFirst().currentStatus().name());
    }

    @Test
    void applicationsContactsActionsTemplatesDashboardAndIsolationWorkTogether() throws Exception {
        AuthResponse owner = registerUser(uniqueEmail("owner"), "demo-pass-123");
        AuthResponse stranger = registerUser(uniqueEmail("stranger"), "demo-pass-123");
        LocalDate today = LocalDate.now();
        LocalDate applicationDate = previousWorkingDay(today);
        LocalDate expectedAdaptiveNudgeDate = addWorkingDays(today, 1);
        int expectedTodayActions = expectedAdaptiveNudgeDate.equals(today) ? 1 : 0;

        MvcResult createResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("companyName", "Intelligenticap"),
                                        Map.entry("jobTitle", "Fullstack Developer"),
                                        Map.entry("applicationDate", applicationDate.toString()),
                                        Map.entry("applicationTime", "10:00"),
                                        Map.entry("channel", "LinkedIn"),
                                        Map.entry("location", "Paris"),
                                        Map.entry("companyType", "STARTUP"),
                                        Map.entry("jobUrl", "https://example.com/jobs/fullstack"),
                                        Map.entry("notes", "Initial outreach sent."),
                                        Map.entry("currentStatus", "APPLIED"),
                                        Map.entry("doNotFollowUp", false)
                                )))
                )
                .andExpect(status().isCreated())
                .andReturn();

        ApplicationDetailResponse application = read(createResult, ApplicationDetailResponse.class);

        mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id())
                                .header("Authorization", bearer(stranger.accessToken()))
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Application not found"));

        MvcResult listResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationSummaryResponse> applications = readList(
                listResult,
                new TypeReference<>() {
                }
        );
        assertEquals(1, applications.size());

        MvcResult updateResult = mockMvc.perform(
                        MockMvcRequestBuilders.put("/api/v1/applications/" + application.id())
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("companyName", "Intelligenticap"),
                                        Map.entry("jobTitle", "Senior Fullstack Developer"),
                                        Map.entry("applicationDate", applicationDate.toString()),
                                        Map.entry("applicationTime", "10:00"),
                                        Map.entry("channel", "LinkedIn"),
                                        Map.entry("location", "Paris"),
                                        Map.entry("companyType", "STARTUP"),
                                        Map.entry("jobUrl", "https://example.com/jobs/fullstack"),
                                        Map.entry("notes", "Updated note."),
                                        Map.entry("doNotFollowUp", false)
                                )))
                )
                .andExpect(status().isOk())
                .andReturn();

        ApplicationDetailResponse updatedApplication = read(updateResult, ApplicationDetailResponse.class);
        assertEquals("Senior Fullstack Developer", updatedApplication.jobTitle());

        MvcResult changeStatusResult = mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/applications/" + application.id() + "/status")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "status", "NO_RESPONSE",
                                        "note", "No reply after a week."
                                )))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStatus").value("NO_RESPONSE"))
                .andReturn();

        ApplicationDetailResponse noResponseApplication = read(changeStatusResult, ApplicationDetailResponse.class);
        assertEquals("NO_RESPONSE", noResponseApplication.currentStatus().name());

        MvcResult statusHistoryResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/status-history")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationStatusHistoryResponse> history = readList(
                statusHistoryResult,
                new TypeReference<>() {
                }
        );
        assertTrue(history.size() >= 2);

        mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/applications/" + application.id() + "/archive")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/applications/" + application.id() + "/unarchive")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(false));

        MvcResult createContactResult = mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications/" + application.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "fullName", "Maya Recruiter",
                                        "email", "maya.recruiter@example.com",
                                        "linkedinUrl", "https://linkedin.com/in/maya-recruiter",
                                        "roleOrTitle", "Talent Partner",
                                        "contactType", "RECRUITER",
                                        "notes", "Primary contact for the role.",
                                        "primaryContact", true
                                )))
                )
                .andExpect(status().isCreated())
                .andReturn();

        ApplicationContactResponse contact = read(createContactResult, ApplicationContactResponse.class);

        MvcResult contactsResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationContactResponse> contacts = readList(
                contactsResult,
                new TypeReference<>() {
                }
        );
        assertEquals(1, contacts.size());

        MvcResult updateContactResult = mockMvc.perform(
                        MockMvcRequestBuilders.put("/api/v1/contacts/" + contact.id())
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "fullName", "Maya Recruiter",
                                        "email", "maya.updated@example.com",
                                        "linkedinUrl", "https://linkedin.com/in/maya-recruiter",
                                        "roleOrTitle", "Senior Talent Partner",
                                        "contactType", "RECRUITER",
                                        "notes", "Updated contact note.",
                                        "primaryContact", true
                                )))
                )
                .andExpect(status().isOk())
                .andReturn();

        ApplicationContactResponse updatedContact = read(updateContactResult, ApplicationContactResponse.class);
        assertEquals("maya.updated@example.com", updatedContact.email());

        MvcResult recommendationResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/recommendation")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        ApplicationRecommendationResponse recommendation = read(
                recommendationResult,
                ApplicationRecommendationResponse.class
        );
        assertEquals("SEND_NUDGE", recommendation.recommendedActionType().name());
        assertEquals(expectedAdaptiveNudgeDate, recommendation.recommendedFor());

        MvcResult actionPlanResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/action-plan")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        ApplicationActionPlanResponse actionPlan = read(actionPlanResult, ApplicationActionPlanResponse.class);
        assertEquals("SEND_NUDGE", actionPlan.recommendation().recommendedActionType().name());
        assertEquals(expectedAdaptiveNudgeDate, actionPlan.recommendation().recommendedFor());
        assertTrue(actionPlan.actions().stream().anyMatch(action -> action.status().name().equals("PENDING")));

        MvcResult boardResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/actions/board")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        ActionsBoardResponse board = read(boardResult, ActionsBoardResponse.class);
        assertEquals(expectedTodayActions, board.todayActions().size());
        assertEquals(0, board.overdueActions().size());

        MvcResult applicationActionsResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/actions")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationActionResponse> actions = readList(
                applicationActionsResult,
                new TypeReference<>() {
                }
        );
        ApplicationActionResponse action = actions.stream()
                .filter(candidate -> candidate.status().name().equals("PENDING"))
                .findFirst()
                .orElseThrow();
        assertEquals(expectedAdaptiveNudgeDate, action.recommendedFor());

        MvcResult templatesResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/suggested-templates")
                                .header("Authorization", bearer(owner.accessToken()))
                                .param("actionId", action.id().toString())
                )
                .andExpect(status().isOk())
                .andReturn();

        SuggestedMessageTemplatesResponse templates = read(
                templatesResult,
                SuggestedMessageTemplatesResponse.class
        );
        assertFalse(templates.templates().isEmpty());

        MvcResult dashboardResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/dashboard/summary")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        DashboardSummaryResponse dashboard = read(dashboardResult, DashboardSummaryResponse.class);
        assertEquals(expectedTodayActions, dashboard.todayActionsCount());
        assertTrue(dashboard.activeApplications() >= 1);

        mockMvc.perform(
                        MockMvcRequestBuilders.patch("/api/v1/actions/" + action.id() + "/done")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of()))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        MvcResult boardAfterDoneResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/actions/board")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        ActionsBoardResponse boardAfterDone = read(boardAfterDoneResult, ActionsBoardResponse.class);
        assertEquals(0, boardAfterDone.todayActions().size());

        mockMvc.perform(
                        MockMvcRequestBuilders.delete("/api/v1/contacts/" + contact.id())
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isNoContent());

        MvcResult contactsAfterDeleteResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + application.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationContactResponse> contactsAfterDelete = readList(
                contactsAfterDeleteResult,
                new TypeReference<>() {
                }
        );
        assertTrue(contactsAfterDelete.isEmpty());
    }

    @Test
    void companyContactSuggestionsReuseExistingPeopleAndPrioritizeSameCity() throws Exception {
        AuthResponse owner = registerUser(uniqueEmail("company-contacts"), "demo-pass-123");
        LocalDate applicationDate = previousWorkingDay(LocalDate.now());

        ApplicationDetailResponse rabatApplication = read(
                mockMvc.perform(
                                MockMvcRequestBuilders.post("/api/v1/applications")
                                        .header("Authorization", bearer(owner.accessToken()))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(Map.ofEntries(
                                                Map.entry("companyName", "Capgemini"),
                                                Map.entry("jobTitle", "Java Engineer"),
                                                Map.entry("applicationDate", applicationDate.toString()),
                                                Map.entry("applicationTime", "10:00"),
                                                Map.entry("channel", "LinkedIn"),
                                                Map.entry("location", "Rabat"),
                                                Map.entry("companyType", "ESN"),
                                                Map.entry("jobUrl", "https://example.com/jobs/java-rabat"),
                                                Map.entry("notes", "First Capgemini application."),
                                                Map.entry("currentStatus", "APPLIED"),
                                                Map.entry("doNotFollowUp", false)
                                        )))
                        )
                        .andExpect(status().isCreated())
                        .andReturn(),
                ApplicationDetailResponse.class
        );

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications/" + rabatApplication.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("fullName", "Amina Rabat"),
                                        Map.entry("email", "amina.rabat@example.com"),
                                        Map.entry("linkedinUrl", "https://linkedin.com/in/amina-rabat"),
                                        Map.entry("city", "Rabat"),
                                        Map.entry("roleOrTitle", "Talent Partner"),
                                        Map.entry("contactType", "RECRUITER"),
                                        Map.entry("notes", "Rabat contact."),
                                        Map.entry("primaryContact", true)
                                )))
                )
                .andExpect(status().isCreated());

        ApplicationDetailResponse casaApplicationA = read(
                mockMvc.perform(
                                MockMvcRequestBuilders.post("/api/v1/applications")
                                        .header("Authorization", bearer(owner.accessToken()))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(Map.ofEntries(
                                                Map.entry("companyName", "Capgemini"),
                                                Map.entry("jobTitle", "Cloud Engineer"),
                                                Map.entry("applicationDate", applicationDate.toString()),
                                                Map.entry("applicationTime", "11:00"),
                                                Map.entry("channel", "LinkedIn"),
                                                Map.entry("location", "Casablanca"),
                                                Map.entry("companyType", "ESN"),
                                                Map.entry("jobUrl", "https://example.com/jobs/cloud-casa"),
                                                Map.entry("notes", "Second Capgemini application."),
                                                Map.entry("currentStatus", "APPLIED"),
                                                Map.entry("doNotFollowUp", false)
                                        )))
                        )
                        .andExpect(status().isCreated())
                        .andReturn(),
                ApplicationDetailResponse.class
        );

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications/" + casaApplicationA.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("fullName", "Meryem Casa"),
                                        Map.entry("email", "meryem.casa@example.com"),
                                        Map.entry("linkedinUrl", "https://linkedin.com/in/meryem-casa"),
                                        Map.entry("city", "Casablanca"),
                                        Map.entry("roleOrTitle", "HR Business Partner"),
                                        Map.entry("contactType", "HR"),
                                        Map.entry("notes", "Casablanca contact."),
                                        Map.entry("primaryContact", true)
                                )))
                )
                .andExpect(status().isCreated());

        ApplicationDetailResponse casaApplicationB = read(
                mockMvc.perform(
                                MockMvcRequestBuilders.post("/api/v1/applications")
                                        .header("Authorization", bearer(owner.accessToken()))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(Map.ofEntries(
                                                Map.entry("companyName", "Capgemini"),
                                                Map.entry("jobTitle", "Platform Engineer"),
                                                Map.entry("applicationDate", applicationDate.toString()),
                                                Map.entry("applicationTime", "14:00"),
                                                Map.entry("channel", "LinkedIn"),
                                                Map.entry("location", "Casablanca"),
                                                Map.entry("companyType", "ESN"),
                                                Map.entry("jobUrl", "https://example.com/jobs/platform-casa"),
                                                Map.entry("notes", "Third Capgemini application."),
                                                Map.entry("currentStatus", "APPLIED"),
                                                Map.entry("doNotFollowUp", false)
                                        )))
                        )
                        .andExpect(status().isCreated())
                        .andReturn(),
                ApplicationDetailResponse.class
        );

        mockMvc.perform(
                        MockMvcRequestBuilders.post("/api/v1/applications/" + casaApplicationB.id() + "/contacts")
                                .header("Authorization", bearer(owner.accessToken()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.ofEntries(
                                        Map.entry("fullName", "Meryem Casa"),
                                        Map.entry("email", "meryem.casa@example.com"),
                                        Map.entry("linkedinUrl", "https://linkedin.com/in/meryem-casa"),
                                        Map.entry("city", "Casa"),
                                        Map.entry("roleOrTitle", "HR Business Partner"),
                                        Map.entry("contactType", "HR"),
                                        Map.entry("notes", "Same person reused."),
                                        Map.entry("primaryContact", false)
                                )))
                )
                .andExpect(status().isCreated());

        ApplicationDetailResponse currentApplication = read(
                mockMvc.perform(
                                MockMvcRequestBuilders.post("/api/v1/applications")
                                        .header("Authorization", bearer(owner.accessToken()))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(json(Map.ofEntries(
                                                Map.entry("companyName", "Capgemini"),
                                                Map.entry("jobTitle", "Data Engineer"),
                                                Map.entry("applicationDate", applicationDate.toString()),
                                                Map.entry("applicationTime", "15:00"),
                                                Map.entry("channel", "LinkedIn"),
                                                Map.entry("location", "Casablanca"),
                                                Map.entry("companyType", "ESN"),
                                                Map.entry("jobUrl", "https://example.com/jobs/data-casa"),
                                                Map.entry("notes", "Current Capgemini application."),
                                                Map.entry("currentStatus", "APPLIED"),
                                                Map.entry("doNotFollowUp", false)
                                        )))
                        )
                        .andExpect(status().isCreated())
                        .andReturn(),
                ApplicationDetailResponse.class
        );

        MvcResult suggestionsResult = mockMvc.perform(
                        MockMvcRequestBuilders.get("/api/v1/applications/" + currentApplication.id() + "/contact-suggestions")
                                .header("Authorization", bearer(owner.accessToken()))
                )
                .andExpect(status().isOk())
                .andReturn();

        List<ApplicationContactSuggestionResponse> suggestions = readList(
                suggestionsResult,
                new TypeReference<>() {
                }
        );

        assertEquals(2, suggestions.size());
        assertEquals("Meryem Casa", suggestions.get(0).fullName());
        assertEquals(2, suggestions.get(0).usageCount());
        assertTrue(suggestions.get(0).sameCityAsCurrentApplication());
        assertEquals("Capgemini", currentApplication.companyName());
        assertEquals("Amina Rabat", suggestions.get(1).fullName());
        assertFalse(suggestions.get(1).sameCityAsCurrentApplication());
    }
}
