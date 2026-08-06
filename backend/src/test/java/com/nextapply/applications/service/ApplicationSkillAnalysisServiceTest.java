package com.nextapply.applications.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationSkillAnalysis;
import com.nextapply.applications.repository.ApplicationSkillAnalysisRepository;
import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.entity.CvSkill;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvSkillRepository;
import com.nextapply.profile.service.analysis.JobOfferAnalysisProvider;
import com.nextapply.profile.service.analysis.JobOfferAnalysisResult;
import com.nextapply.profile.service.analysis.SkillCatalogService;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationSkillAnalysisServiceTest {

    @Mock
    private CandidateCvRepository candidateCvRepository;

    @Mock
    private CvSkillRepository cvSkillRepository;

    @Mock
    private ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository;

    @Mock
    private JobOfferAnalysisProvider jobOfferAnalysisProvider;

    private ApplicationSkillAnalysisService applicationSkillAnalysisService;

    @BeforeEach
    void setUp() {
        applicationSkillAnalysisService = new ApplicationSkillAnalysisService(
                candidateCvRepository,
                cvSkillRepository,
                applicationSkillAnalysisRepository,
                jobOfferAnalysisProvider,
                new SkillCatalogService(new ObjectMapper())
        );
    }

    @Test
    void syncForApplicationAutoSelectsUpToFourSkillsAndReplacesStaleRelevantSkills() {
        User user = buildUser(List.of("java", "spring boot", "postgres", "rest api", "docker"));
        CandidateCv cv = buildCv(user);
        Application application = buildApplication(user, cv, """
                Backend engineer role
                Required: Java, Spring Boot, PostgreSQL, REST APIs, Docker
                Preferred: AWS
                """);
        application.setRelevantSkills(List.of("Legacy skill"));

        when(jobOfferAnalysisProvider.analyze(application.getJobDescription())).thenReturn(new JobOfferAnalysisResult(
                "deterministic",
                "v1",
                List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Docker"),
                List.of("AWS"),
                null,
                null,
                null,
                List.of("Build APIs")
        ));
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv)).thenReturn(List.of());
        when(applicationSkillAnalysisRepository.findByApplication(application)).thenReturn(Optional.empty());
        when(applicationSkillAnalysisRepository.saveAndFlush(any(ApplicationSkillAnalysis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationSkillAnalysisService.syncForApplication(application, user, List.of("Legacy skill"));

        assertEquals(List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Docker"), application.getRequiredSkills());
        assertEquals(List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs"), application.getRelevantSkills());
        assertNotNull(application.getSkillAnalysis());
        assertEquals(List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs"),
                application.getSkillAnalysis().getSelectedSkills());
        assertEquals(List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Docker"),
                application.getSkillAnalysis().getMatchedSkills());
    }

    @Test
    void syncForApplicationRemovesExistingAnalysisWhenJobDescriptionBecomesUnavailable() {
        User user = buildUser(List.of("Java"));
        CandidateCv cv = buildCv(user);
        Application application = buildApplication(user, cv, "   ");
        ApplicationSkillAnalysis existingAnalysis = new ApplicationSkillAnalysis();
        existingAnalysis.setApplication(application);
        application.setSkillAnalysis(existingAnalysis);

        when(applicationSkillAnalysisRepository.findByApplication(application)).thenReturn(Optional.of(existingAnalysis));

        applicationSkillAnalysisService.syncForApplication(application, user, List.of("Java"));

        verify(applicationSkillAnalysisRepository).delete(existingAnalysis);
        assertNull(application.getSkillAnalysis());
    }

    @Test
    void syncForApplicationMatchesOfferSkillsUsingContainedCvVariants() {
        User user = buildUser(List.of());
        CandidateCv cv = buildCv(user);
        CvSkill aspNetCore = buildVerifiedCvSkill(cv, "ASP.NET Core", "ASP.NET Core");
        Application application = buildApplication(user, cv, """
                Backend engineer role
                Required: .NET Core
                Preferred: React
                """);

        when(jobOfferAnalysisProvider.analyze(application.getJobDescription())).thenReturn(new JobOfferAnalysisResult(
                "deterministic",
                "v1",
                List.of(".NET Core"),
                List.of(),
                null,
                null,
                null,
                List.of("Build APIs")
        ));
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv))
                .thenReturn(List.of(aspNetCore));
        when(applicationSkillAnalysisRepository.findByApplication(application)).thenReturn(Optional.empty());
        when(applicationSkillAnalysisRepository.saveAndFlush(any(ApplicationSkillAnalysis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationSkillAnalysisService.syncForApplication(application, user, List.of());

        assertEquals(List.of(".NET"), application.getRequiredSkills());
        assertEquals(List.of(".NET"), application.getRelevantSkills());
        assertEquals(List.of(".NET"), application.getSkillAnalysis().getMatchedSkills());
        assertEquals(List.of(), application.getSkillAnalysis().getMissingSkills());
    }

    @Test
    void syncForApplicationMatchesDotNetOfferSkillsDespiteInvisibleClipboardCharacters() {
        User user = buildUser(List.of());
        CandidateCv cv = buildCv(user);
        CvSkill aspNetCore = buildVerifiedCvSkill(cv, "ASP.NET Core", "ASP.NET Core");
        CvSkill blazor = buildVerifiedCvSkill(cv, "Blazor", "Blazor");
        CvSkill typeScript = buildVerifiedCvSkill(cv, "TypeScript", "TypeScript");
        Application application = buildApplication(user, cv, """
                Ce que nous offrons
                Environnement technique moderne (.N\u200BET Core, Blazor, TypeScript).
                """);

        when(jobOfferAnalysisProvider.analyze(application.getJobDescription())).thenReturn(new JobOfferAnalysisResult(
                "deterministic",
                "v1",
                List.of(".N\u200BET Core", "Blazor", "TypeScript"),
                List.of(),
                null,
                null,
                null,
                List.of("Build APIs")
        ));
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv))
                .thenReturn(List.of(aspNetCore, blazor, typeScript));
        when(applicationSkillAnalysisRepository.findByApplication(application)).thenReturn(Optional.empty());
        when(applicationSkillAnalysisRepository.saveAndFlush(any(ApplicationSkillAnalysis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationSkillAnalysisService.syncForApplication(application, user, List.of());

        assertEquals(List.of(".NET", "Blazor", "TypeScript"), application.getRequiredSkills());
        assertEquals(List.of(".NET", "Blazor", "TypeScript"), application.getRelevantSkills());
        assertEquals(List.of(".NET", "Blazor", "TypeScript"), application.getSkillAnalysis().getMatchedSkills());
    }

    @Test
    void syncForApplicationPrioritizesExplicitStackSignalsForAutoSelection() {
        User user = buildUser(List.of());
        CandidateCv cv = buildCv(user);
        List<CvSkill> cvSkills = List.of(
                buildVerifiedCvSkill(cv, ".NET", ".NET"),
                buildVerifiedCvSkill(cv, "REST APIs", "REST APIs"),
                buildVerifiedCvSkill(cv, "TypeScript", "TypeScript"),
                buildVerifiedCvSkill(cv, "Blazor", "Blazor"),
                buildVerifiedCvSkill(cv, "CI/CD", "CI/CD")
        );
        Application application = buildApplication(user, cv, """
                Développeur .NET Casablanca, Maroc
                Ce que nous offrons
                Intégration au sein d'une équipe de développement structurée autour de 2 niveaux de séniorité.
                Projets couvrant l'ensemble du cycle applicatif : conception, développement, delivery.
                Environnement technique moderne (.NET Core, Blazor, TypeScript, CI/CD).
                """);

        when(jobOfferAnalysisProvider.analyze(application.getJobDescription())).thenReturn(new JobOfferAnalysisResult(
                "deterministic",
                "v1",
                List.of(".NET", "REST APIs", "TypeScript", "Blazor", "CI/CD"),
                List.of(),
                null,
                null,
                null,
                List.of("Build APIs")
        ));
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv))
                .thenReturn(cvSkills);
        when(applicationSkillAnalysisRepository.findByApplication(application)).thenReturn(Optional.empty());
        when(applicationSkillAnalysisRepository.saveAndFlush(any(ApplicationSkillAnalysis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationSkillAnalysisService.syncForApplication(application, user, List.of());

        assertEquals(List.of(".NET", "TypeScript", "Blazor", "CI/CD"), application.getRelevantSkills());
        assertEquals(List.of(".NET", "REST APIs", "TypeScript", "Blazor", "CI/CD"),
                application.getSkillAnalysis().getMatchedSkills());
    }

    private User buildUser(List<String> mainSkills) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setMainSkills(mainSkills);
        return user;
    }

    private CandidateCv buildCv(User user) {
        CandidateCv cv = new CandidateCv();
        cv.setId(UUID.randomUUID());
        cv.setUser(user);
        cv.setDisplayName("Primary CV");
        return cv;
    }

    private CvSkill buildVerifiedCvSkill(CandidateCv cv, String canonicalName, String displayName) {
        CvSkill skill = new CvSkill();
        skill.setCv(cv);
        skill.setCanonicalName(canonicalName);
        skill.setDisplayName(displayName);
        skill.setVerified(true);
        return skill;
    }

    private Application buildApplication(User user, CandidateCv cv, String jobDescription) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setSelectedCv(cv);
        application.setJobDescription(jobDescription);
        application.setRelevantSkills(List.of());
        application.setRequiredSkills(List.of());
        return application;
    }
}
