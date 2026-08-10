package com.nextapply.profile.service.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SkillCatalogServiceTest {

    private SkillCatalogService skillCatalogService;

    @BeforeEach
    void setUp() {
        skillCatalogService = new SkillCatalogService(new ObjectMapper());
    }

    @Test
    void detectSkillsDoesNotPromoteProfileLinksAsGitEvidence() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills(
                "linkedin.com/in/moussa-bouare | github.com/moussa667"
        );

        assertFalse(detectedSkills.stream().anyMatch(skill -> skill.canonicalName().equals("Git")));
    }

    @Test
    void detectSkillsSplitsTitleBarsIntoAtomicEvidence() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills(
                "DEVELOPPEUR .NET JUNIOR | C# | ASP.NET Core | API REST"
        );

        assertEquals("C#", evidenceFor(detectedSkills, "C#"));
        assertEquals("ASP.NET Core", evidenceFor(detectedSkills, "ASP.NET Core"));
        assertEquals("API REST", evidenceFor(detectedSkills, "REST APIs"));
    }

    @Test
    void detectSkillsExtractsSpecificSpringBootEvidenceFromMixedStacks() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills(
                "avec Java/Spring Boot et MySQL."
        );

        assertEquals("Spring Boot", evidenceFor(detectedSkills, "Spring Boot"));
        assertEquals("MySQL", evidenceFor(detectedSkills, "MySQL"));
    }

    @Test
    void detectSkillsCoversDenseDotNetFullStackCvSections() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills("""
                C# & .NET : C#, .NET 8, ASP.NET Core Web API, Blazor, composants Razor, EF Core, API REST
                Frontend : TypeScript, JavaScript, HTML5, CSS3, React, Vue 3, Angular
                Architecture & qualite : Swagger/OpenAPI
                Donnees & Delivery : SQL Server, PostgreSQL, MySQL, MongoDB, Git/GitHub, Docker, AWS, notions CI/CD
                """);

        assertContainsSkill(detectedSkills, ".NET");
        assertContainsSkill(detectedSkills, "Blazor");
        assertContainsSkill(detectedSkills, "Razor");
        assertContainsSkill(detectedSkills, "Entity Framework Core");
        assertContainsSkill(detectedSkills, "Vue.js");
        assertContainsSkill(detectedSkills, "HTML/CSS");
        assertContainsSkill(detectedSkills, "Swagger/OpenAPI");
        assertContainsSkill(detectedSkills, "MongoDB");
        assertContainsSkill(detectedSkills, "SQL Server");
        assertContainsSkill(detectedSkills, "MySQL");
        assertContainsSkill(detectedSkills, "Git");
        assertContainsSkill(detectedSkills, "CI/CD");
    }

    @Test
    void detectSkillsFindsDotNetCoreInsideOfferTechnologyLists() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills(
                "Environnement technique moderne (.NET Core, Blazor, TypeScript, CI/CD)."
        );

        assertContainsSkill(detectedSkills, ".NET");
        assertContainsSkill(detectedSkills, "Blazor");
        assertContainsSkill(detectedSkills, "TypeScript");
        assertContainsSkill(detectedSkills, "CI/CD");
    }

    @Test
    void detectSkillsKeepsEmbeddedDotNetAndRestApisInsideLongOfferSentences() {
        List<DetectedSkill> detectedSkills = skillCatalogService.detectSkills("""
                Développeur .NET Casablanca, Maroc Les employés travaillent en mode hybride Temps complet.
                Missions principales: Concevoir et développer des APIs REST robustes et performantes avec .NET Core.
                Développer des interfaces Blazor et TypeScript pour les écrans métier.
                """);

        assertContainsSkill(detectedSkills, ".NET");
        assertContainsSkill(detectedSkills, "REST APIs");
        assertContainsSkill(detectedSkills, "Blazor");
        assertContainsSkill(detectedSkills, "TypeScript");
    }

    @Test
    void resolveCatalogMatchDoesNotThrowWhenFragmentHasNoAlphanumericContent() {
        Optional<SkillCatalogService.CatalogSkillMatch> match = skillCatalogService.resolveCatalogMatch("---");

        assertTrue(match.isEmpty());
    }

    @Test
    void normalizeSkillLabelDoesNotThrowWhenLabelHasNoAlphanumericContent() {
        assertEquals("---", skillCatalogService.normalizeSkillLabel("---"));
    }

    private String evidenceFor(List<DetectedSkill> detectedSkills, String canonicalName) {
        DetectedSkill detectedSkill = detectedSkills.stream()
                .filter(skill -> skill.canonicalName().equals(canonicalName))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing detected skill: " + canonicalName));

        assertNotNull(detectedSkill.evidenceExcerpt());
        return detectedSkill.evidenceExcerpt();
    }

    private void assertContainsSkill(List<DetectedSkill> detectedSkills, String canonicalName) {
        assertTrue(
                detectedSkills.stream().anyMatch(skill -> skill.canonicalName().equals(canonicalName)),
                () -> "Missing detected skill: " + canonicalName
        );
    }
}
