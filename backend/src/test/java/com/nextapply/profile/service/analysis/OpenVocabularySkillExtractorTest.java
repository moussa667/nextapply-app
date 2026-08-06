package com.nextapply.profile.service.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class OpenVocabularySkillExtractorTest {

    private OpenVocabularySkillExtractor openVocabularySkillExtractor;

    @BeforeEach
    void setUp() {
        SkillCatalogService skillCatalogService = new SkillCatalogService(new ObjectMapper());
        SkillEvidenceValidator skillEvidenceValidator = new SkillEvidenceValidator();
        StructuredCvDocumentParser structuredCvDocumentParser = new StructuredCvDocumentParser();
        SectionBasedFallbackSkillExtractionProvider fallbackProvider =
                new SectionBasedFallbackSkillExtractionProvider(skillCatalogService, skillEvidenceValidator);

        openVocabularySkillExtractor = new OpenVocabularySkillExtractor(
                structuredCvDocumentParser,
                List.of(fallbackProvider),
                skillCatalogService,
                skillEvidenceValidator
        );
    }

    @Test
    void extractKeepsSpecificDeveloperSignalsFromStructuredSkillSection() {
        List<DetectedSkill> detectedSkills = openVocabularySkillExtractor.extract("""
                MOUSSA BOUARE
                DÉVELOPPEUR .NET CORE | BLAZOR | TYPESCRIPT | API REST

                COMPÉTENCES
                C# & .NET : C#, .NET 8, ASP.NET Core Web API, Blazor, composants Razor, EF Core, API REST
                Frontend : TypeScript, JavaScript, HTML5, CSS3, React, Vue 3, Angular
                Données & Delivery : SQL Server, PostgreSQL, MySQL, MongoDB, Git/GitHub, Docker, AWS, notions CI/CD
                """);

        assertContainsSkill(detectedSkills, ".NET");
        assertContainsSkill(detectedSkills, "ASP.NET Core");
        assertContainsSkill(detectedSkills, "SQL Server");
        assertContainsSkill(detectedSkills, "MySQL");
        assertContainsSkill(detectedSkills, "PostgreSQL");
        assertContainsSkill(detectedSkills, "Git");
        assertContainsSkill(detectedSkills, "AWS");
        assertContainsSkill(detectedSkills, "CI/CD");
        assertFalse(containsSkill(detectedSkills, "GitHub"));

        DetectedSkill gitSkill = getSkill(detectedSkills, "Git");
        assertEquals(CvSkillCategory.TOOL, gitSkill.category());
        assertEquals(CvSkillSourceSection.SKILLS, gitSkill.sourceSection());
        assertEquals("Git/GitHub", gitSkill.evidenceExcerpt());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openVocabularyCvSamples")
    void extractHandlesMultipleProfessions(String scenario, String cvText, List<String> expectedSkills) {
        List<DetectedSkill> detectedSkills = openVocabularySkillExtractor.extract(cvText);

        for (String expectedSkill : expectedSkills) {
            assertContainsSkill(detectedSkills, expectedSkill);
        }
    }

    @Test
    void extractKeepsOnlySkillsAndProfileSignals() {
        List<DetectedSkill> detectedSkills = openVocabularySkillExtractor.extract("""
                MOUSSA BOUARE
                Casablanca, Maroc
                linkedin.com/in/moussa-bouare | github.com/moussa667

                PROFIL
                Ingénieur logiciel .NET. Pratique de Git, Docker et des environnements Agile ; notions d'intégration CI/CD.

                EXPÉRIENCE PROFESSIONNELLE
                Développé une application web en C# pour gérer les réservations à Casablanca.
                Automatisé la planification round-robin et la correction d'anomalies.

                CERTIFICATIONS
                ACLS, BLS

                LANGUAGES
                French, English

                COMPÉTENCES
                ASP.NET Core, TypeScript, PostgreSQL, MongoDB
                """);

        assertContainsSkill(detectedSkills, "Git");
        assertContainsSkill(detectedSkills, "Docker");
        assertContainsSkill(detectedSkills, "CI/CD");
        assertContainsSkill(detectedSkills, "ASP.NET Core");
        assertContainsSkill(detectedSkills, "TypeScript");
        assertContainsSkill(detectedSkills, "PostgreSQL");
        assertContainsSkill(detectedSkills, "MongoDB");

        DetectedSkill gitSkill = getSkill(detectedSkills, "Git");
        DetectedSkill aspNetSkill = getSkill(detectedSkills, "ASP.NET Core");

        assertEquals(CvSkillSourceSection.SUMMARY, gitSkill.sourceSection());
        assertEquals(CvSkillSourceSection.SKILLS, aspNetSkill.sourceSection());
        assertFalse(containsSkill(detectedSkills, "Casablanca"));
        assertFalse(containsSkill(detectedSkills, "Moussa667"));
        assertFalse(containsSkill(detectedSkills, "Github.com"));
        assertFalse(containsSkill(detectedSkills, "Round Robin"));
        assertFalse(containsSkill(detectedSkills, "Correction D Anomalies"));
        assertFalse(containsSkill(detectedSkills, "ACLS"));
        assertFalse(containsSkill(detectedSkills, "English"));
    }

    private static Stream<Arguments> openVocabularyCvSamples() {
        return Stream.of(
                Arguments.of(
                        "developer-fr",
                        """
                                PROFIL
                                Développeur full-stack orienté APIs.

                                COMPÉTENCES
                                ASP.NET Core, Blazor, TypeScript, PostgreSQL, Docker, Azure DevOps
                                """,
                        List.of("ASP.NET Core", "Blazor", "TypeScript", "PostgreSQL", "Docker", "Azure Devops")
                ),
                Arguments.of(
                        "nurse-fr",
                        """
                                PROFIL
                                Infirmière diplômée d'État en service d'urgence.

                                COMPÉTENCES
                                triage patient, soins postopératoires, administration médicamenteuse, dossier patient informatisé, prélèvements sanguins
                                """,
                        List.of(
                                "Triage Patient",
                                "Soins Postopératoires",
                                "Administration Médicamenteuse",
                                "Dossier Patient Informatisé",
                                "Prélèvements Sanguins"
                        )
                ),
                Arguments.of(
                        "accountant-fr",
                        """
                                PROFIL
                                Comptable générale avec expérience en clôture et reporting.

                                COMPÉTENCES
                                clôture mensuelle, reporting financier, analyse de trésorerie, SAP, Excel avancé, TVA, IFRS
                                """,
                        List.of(
                                "Clôture Mensuelle",
                                "Reporting Financier",
                                "Analyse De Trésorerie",
                                "SAP",
                                "Excel Avancé",
                                "TVA",
                                "IFRS"
                        )
                ),
                Arguments.of(
                        "marketing-en",
                        """
                                PROFILE
                                Growth marketer focused on acquisition.

                                SKILLS
                                SEO, content strategy, email marketing, Google Analytics, Meta Ads, campaign reporting
                                """,
                        List.of(
                                "SEO",
                                "Content Strategy",
                                "Email Marketing",
                                "Google Analytics",
                                "Meta Ads",
                                "Campaign Reporting"
                        )
                ),
                Arguments.of(
                        "network-telecom-fr",
                        """
                                PROFIL
                                Technicien réseau et télécom.

                                COMPÉTENCES
                                Cisco, routage IP, switching, fibre optique, VoIP, supervision réseau
                                """,
                        List.of("Cisco", "Routage IP", "Switching", "Fibre Optique", "VoIP", "Supervision Réseau")
                ),
                Arguments.of(
                        "sales-en",
                        """
                                PROFILE
                                Account executive handling mid-market accounts.

                                SKILLS
                                lead generation, negotiation, CRM, Salesforce, pipeline management, account expansion
                                """,
                        List.of(
                                "Lead Generation",
                                "Negotiation",
                                "CRM",
                                "Salesforce",
                                "Pipeline Management",
                                "Account Expansion"
                        )
                ),
                Arguments.of(
                        "hr-fr",
                        """
                                PROFIL
                                Chargée RH généraliste.

                                COMPÉTENCES
                                recrutement, onboarding, entretiens structurés, gestion de paie, marque employeur
                                """,
                        List.of("Recrutement", "Onboarding", "Entretiens Structurés", "Gestion De Paie", "Marque Employeur")
                )
        );
    }

    private void assertContainsSkill(List<DetectedSkill> detectedSkills, String expectedSkill) {
        assertTrue(
                containsSkill(detectedSkills, expectedSkill),
                () -> "Missing detected skill: " + expectedSkill + " in " + detectedSkills.stream().map(DetectedSkill::displayName).toList()
        );
    }

    private boolean containsSkill(List<DetectedSkill> detectedSkills, String expectedSkill) {
        String expectedKey = normalizeKey(expectedSkill);
        return detectedSkills.stream()
                .map(DetectedSkill::displayName)
                .map(this::normalizeKey)
                .anyMatch(expectedKey::equals);
    }

    private DetectedSkill getSkill(List<DetectedSkill> detectedSkills, String expectedSkill) {
        String expectedKey = normalizeKey(expectedSkill);
        return detectedSkills.stream()
                .filter(skill -> normalizeKey(skill.displayName()).equals(expectedKey))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing detected skill: " + expectedSkill));
    }

    private String normalizeKey(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9#+/. ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
