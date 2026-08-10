package com.nextapply.profile.service.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextapply.profile.config.AnalysisProperties;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DeterministicJobOfferAnalysisProviderTest {

    private DeterministicJobOfferAnalysisProvider provider;

    @BeforeEach
    void setUp() {
        provider = new DeterministicJobOfferAnalysisProvider(
                new SkillCatalogService(new ObjectMapper()),
                new AnalysisProperties()
        );
    }

    @Test
    void analyzeFallsBackToAllDetectedSkillsWhenOfferHasNoRequiredMarkers() {
        JobOfferAnalysisResult result = provider.analyze("""
                Participer aux choix techniques et aux revues de code au sein de l'équipe.
                Informations supplémentaires
                Ce que nous offrons

                Intégration au sein d'une équipe de développement structurée autour de 2 niveaux de séniorité.
                Projets couvrant l'ensemble du cycle applicatif : conception, développement, delivery.
                Environnement technique moderne (.NET Core, Blazor, TypeScript, CI/CD).
                """);

        assertEquals(4, result.requiredSkills().size());
        assertTrue(result.requiredSkills().contains(".NET"));
        assertTrue(result.requiredSkills().contains("Blazor"));
        assertTrue(result.requiredSkills().contains("TypeScript"));
        assertTrue(result.requiredSkills().contains("CI/CD"));
        assertTrue(result.preferredSkills().isEmpty());
    }

    @Test
    void analyzeIgnoresInvisibleClipboardCharactersInsideTechnologyNames() {
        JobOfferAnalysisResult result = provider.analyze("""
                Ce que nous offrons

                Environnement technique moderne (.N\u200BET Core, Blazor, TypeScript, CI/\u200BCD).
                """);

        assertTrue(result.requiredSkills().contains(".NET"));
        assertTrue(result.requiredSkills().contains("Blazor"));
        assertTrue(result.requiredSkills().contains("TypeScript"));
        assertTrue(result.requiredSkills().contains("CI/CD"));
    }

    @Test
    void analyzeKeepsDotNetAndRestApisInLongRealisticOfferText() {
        JobOfferAnalysisResult result = provider.analyze("""
                Développeur .NET Casablanca, Maroc
                Les employés travaillent en mode hybride
                Temps complet
                Description de l'entreprise
                Missions principales:
                Concevoir et développer des APIs REST robustes et performantes avec .NET Core.
                Développer des interfaces Blazor et TypeScript pour les écrans métier.
                Ce que nous offrons
                Intégration au sein d'une équipe de développement structurée autour de 2 niveaux de séniorité.
                Projets couvrant l'ensemble du cycle applicatif : conception, développement, delivery.
                Environnement technique moderne (.NET Core, Blazor, TypeScript, CI/CD).
                En cliquant sur le lien ci-dessus ou sur tout autre lien externe figurant dans cette publication, vous quittez ce site et accédez à un site web tiers dont les conditions d'utilisation et la politique de confidentialité s'appliquent.
                """);

        assertTrue(result.requiredSkills().contains(".NET"));
        assertTrue(result.requiredSkills().contains("REST APIs"));
        assertTrue(result.requiredSkills().contains("Blazor"));
        assertTrue(result.requiredSkills().contains("TypeScript"));
        assertTrue(result.requiredSkills().contains("CI/CD"));
    }

    @Test
    void analyzeDoesNotDropSkillsListedOneBulletPerLine() {
        JobOfferAnalysisResult result = provider.analyze("""
                Frontend Skills

                - HTML5
                - Vue.js, JavaScript, PostgreSQL, SQL, React

                Backend Skills

                - Strong proficiency in Java
                - Spring Boot
                - JPA / Hibernate
                """);

        assertTrue(
                result.requiredSkills().contains("Java") || result.preferredSkills().contains("Java"),
                () -> "Java should not disappear from both required and preferred: " + result.requiredSkills()
        );
        assertTrue(
                result.requiredSkills().contains("Spring Boot") || result.preferredSkills().contains("Spring Boot"),
                () -> "Spring Boot should not disappear from both required and preferred: " + result.requiredSkills()
        );
    }

    @Test
    void analyzeKeepsTitleAndTechnologyStackSkillsWhenRequiredLineIsNarrower() {
        JobOfferAnalysisResult result = provider.analyze("""
                Développeur .NET Casablanca, Maroc
                Ce que nous offrons
                Environnement technique moderne (.NET Core, Blazor, TypeScript, CI/CD).
                Compétences requises : Blazor, TypeScript.
                """);

        assertTrue(result.requiredSkills().contains(".NET"));
        assertTrue(result.requiredSkills().contains("Blazor"));
        assertTrue(result.requiredSkills().contains("TypeScript"));
        assertTrue(result.requiredSkills().contains("CI/CD"));
    }
}
