package com.nextapply.applications.service;

import com.nextapply.applications.dto.AnalyzeJobOfferRequest;
import com.nextapply.applications.dto.JobOfferAnalysisResponse;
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
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.entity.User;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationSkillAnalysisService {

    private static final int MAX_SELECTED_SKILLS = 4;

    private final CandidateCvRepository candidateCvRepository;
    private final CvSkillRepository cvSkillRepository;
    private final ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository;
    private final JobOfferAnalysisProvider jobOfferAnalysisProvider;
    private final SkillCatalogService skillCatalogService;

    public ApplicationSkillAnalysisService(
            CandidateCvRepository candidateCvRepository,
            CvSkillRepository cvSkillRepository,
            ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository,
            JobOfferAnalysisProvider jobOfferAnalysisProvider,
            SkillCatalogService skillCatalogService
    ) {
        this.candidateCvRepository = candidateCvRepository;
        this.cvSkillRepository = cvSkillRepository;
        this.applicationSkillAnalysisRepository = applicationSkillAnalysisRepository;
        this.jobOfferAnalysisProvider = jobOfferAnalysisProvider;
        this.skillCatalogService = skillCatalogService;
    }

    @Transactional(readOnly = true)
    public JobOfferAnalysisResponse preview(User currentUser, AnalyzeJobOfferRequest request) {
        CandidateCv cv = candidateCvRepository.findByIdAndUser(request.cvId(), currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "CV not found"));
        return analyze(currentUser, cv, request.jobDescription(), request.selectedSkills());
    }

    @Transactional
    public void syncForApplication(Application application, User currentUser, List<String> requestedRelevantSkills) {
        CandidateCv selectedCv = application.getSelectedCv();
        String jobDescription = application.getJobDescription();

        if (selectedCv == null || jobDescription == null || jobDescription.isBlank()) {
            applicationSkillAnalysisRepository.findByApplication(application)
                    .ifPresent(applicationSkillAnalysisRepository::delete);
            application.setSkillAnalysis(null);
            return;
        }

        JobOfferAnalysisResponse response = analyze(currentUser, selectedCv, jobDescription, requestedRelevantSkills);
        ApplicationSkillAnalysis analysis = applicationSkillAnalysisRepository.findByApplication(application)
                .orElseGet(ApplicationSkillAnalysis::new);
        analysis.setApplication(application);
        analysis.setCv(selectedCv);
        analysis.setRequiredSkills(response.requiredSkills());
        analysis.setPreferredSkills(response.preferredSkills());
        analysis.setMatchedSkills(response.matchedSkills());
        analysis.setPreferredMatchedSkills(response.preferredMatchedSkills());
        analysis.setMissingSkills(response.missingSkills());
        analysis.setSelectedSkills(response.selectedSkills());
        analysis.setAnalysisProvider(response.analysisProvider());
        analysis.setAnalysisVersion(response.analysisVersion());
        analysis.setExperienceRequirement(response.experienceRequirement());
        analysis.setContractType(response.contractType());
        analysis.setDetectedLocation(response.detectedLocation());
        analysis.setPrimaryResponsibilities(response.primaryResponsibilities());
        applicationSkillAnalysisRepository.saveAndFlush(analysis);

        application.setRequiredSkills(response.requiredSkills());
        application.setRelevantSkills(response.selectedSkills());
        application.setSkillAnalysis(analysis);
    }

    private JobOfferAnalysisResponse analyze(
            User currentUser,
            CandidateCv cv,
            String jobDescription,
            List<String> requestedSelectedSkills
    ) {
        if (jobDescription == null || jobDescription.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Job description is required for analysis");
        }

        JobOfferAnalysisResult offerAnalysis = jobOfferAnalysisProvider.analyze(jobDescription);
        Map<String, String> eligibleSkills = resolveEligibleSkills(currentUser, cv);

        List<String> requiredSkills = normalizeSkillList(offerAnalysis.requiredSkills());
        List<String> preferredSkills = normalizeSkillList(offerAnalysis.preferredSkills());
        List<String> matchedSkills = resolveMatches(requiredSkills, preferredSkills, eligibleSkills);
        List<String> preferredMatchedSkills = preferredSkills.stream()
                .filter(skill -> hasEligibleMatch(skill, eligibleSkills))
                .toList();
        List<String> missingSkills = resolveMissingSkills(requiredSkills, preferredSkills, eligibleSkills);
        List<String> autoSelectedSkills = resolveAutoSelectedSkills(
                jobDescription,
                requiredSkills,
                preferredSkills,
                matchedSkills
        );
        List<String> requestedSelected = filterRequestedSelectedSkills(requestedSelectedSkills, matchedSkills);
        List<String> selectedSkills = requestedSelected.isEmpty() ? autoSelectedSkills : requestedSelected;

        return new JobOfferAnalysisResponse(
                cv.getId(),
                requiredSkills,
                preferredSkills,
                matchedSkills,
                preferredMatchedSkills,
                missingSkills,
                selectedSkills,
                offerAnalysis.provider(),
                offerAnalysis.version(),
                offerAnalysis.experienceRequirement(),
                offerAnalysis.contractType(),
                offerAnalysis.detectedLocation(),
                offerAnalysis.primaryResponsibilities(),
                matchedSkills.isEmpty()
        );
    }

    private Map<String, String> resolveEligibleSkills(User currentUser, CandidateCv cv) {
        Map<String, String> eligibleSkills = new LinkedHashMap<>();
        for (String mainSkill : currentUser.getMainSkills()) {
            addEligibleSkill(eligibleSkills, mainSkill);
        }

        List<CvSkill> cvSkills = cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv);
        for (CvSkill cvSkill : cvSkills) {
            if (!cvSkill.isVerified() && !cvSkill.isManuallyAdded()) {
                continue;
            }

            addEligibleSkill(eligibleSkills, cvSkill.getCanonicalName());
            addEligibleSkill(eligibleSkills, cvSkill.getDisplayName());
        }

        return eligibleSkills;
    }

    private List<String> normalizeSkillList(List<String> rawSkills) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }

        Set<String> normalizedSkills = new LinkedHashSet<>();
        for (String rawSkill : rawSkills) {
            String normalized = skillCatalogService.normalizeSkillLabel(rawSkill);
            if (normalized != null) {
                normalizedSkills.add(normalized);
            }
        }
        return List.copyOf(normalizedSkills);
    }

    private List<String> resolveMatches(
            List<String> requiredSkills,
            List<String> preferredSkills,
            Map<String, String> eligibleSkills
    ) {
        List<String> orderedOfferSkills = new ArrayList<>(requiredSkills);
        for (String preferredSkill : preferredSkills) {
            if (!orderedOfferSkills.contains(preferredSkill)) {
                orderedOfferSkills.add(preferredSkill);
            }
        }

        List<String> matches = new ArrayList<>();
        for (String offerSkill : orderedOfferSkills) {
            if (hasEligibleMatch(offerSkill, eligibleSkills)) {
                matches.add(offerSkill);
            }
        }
        return List.copyOf(matches);
    }

    private List<String> resolveMissingSkills(
            List<String> requiredSkills,
            List<String> preferredSkills,
            Map<String, String> eligibleSkills
    ) {
        List<String> orderedOfferSkills = new ArrayList<>(requiredSkills);
        for (String preferredSkill : preferredSkills) {
            if (!orderedOfferSkills.contains(preferredSkill)) {
                orderedOfferSkills.add(preferredSkill);
            }
        }

        List<String> missing = new ArrayList<>();
        for (String offerSkill : orderedOfferSkills) {
            if (!hasEligibleMatch(offerSkill, eligibleSkills)) {
                missing.add(offerSkill);
            }
        }
        return List.copyOf(missing);
    }

    private void addEligibleSkill(Map<String, String> eligibleSkills, String rawSkill) {
        String normalized = skillCatalogService.normalizeSkillLabel(rawSkill);
        if (normalized != null) {
            eligibleSkills.putIfAbsent(normalized.toLowerCase(Locale.ROOT), normalized);
        }
    }

    private boolean hasEligibleMatch(String offerSkill, Map<String, String> eligibleSkills) {
        String normalizedOfferSkill = skillCatalogService.normalizeSkillLabel(offerSkill);
        if (normalizedOfferSkill == null) {
            return false;
        }

        if (eligibleSkills.containsKey(normalizedOfferSkill.toLowerCase(Locale.ROOT))) {
            return true;
        }

        for (String eligibleSkill : eligibleSkills.values()) {
            if (SkillTextSupport.skillsLooselyMatch(normalizedOfferSkill, eligibleSkill)) {
                return true;
            }
        }

        return false;
    }

    private List<String> resolveAutoSelectedSkills(
            String jobDescription,
            List<String> requiredSkills,
            List<String> preferredSkills,
            List<String> matchedSkills
    ) {
        List<String> ordered = new ArrayList<>();
        for (String requiredSkill : requiredSkills) {
            if (matchedSkills.contains(requiredSkill) && !ordered.contains(requiredSkill)) {
                ordered.add(requiredSkill);
            }
        }
        for (String preferredSkill : preferredSkills) {
            if (matchedSkills.contains(preferredSkill) && !ordered.contains(preferredSkill)) {
                ordered.add(preferredSkill);
            }
        }
        for (String matchedSkill : matchedSkills) {
            if (!ordered.contains(matchedSkill)) {
                ordered.add(matchedSkill);
            }
        }

        Map<String, Integer> baseOrder = new LinkedHashMap<>();
        for (int index = 0; index < ordered.size(); index++) {
            baseOrder.put(ordered.get(index), index);
        }

        Map<String, Integer> priorityScores = buildAutoSelectionScores(
                jobDescription,
                ordered,
                requiredSkills,
                preferredSkills
        );
        ordered.sort((left, right) -> {
            int scoreComparison = Integer.compare(
                    priorityScores.getOrDefault(right, 0),
                    priorityScores.getOrDefault(left, 0)
            );
            if (scoreComparison != 0) {
                return scoreComparison;
            }

            return Integer.compare(
                    baseOrder.getOrDefault(left, Integer.MAX_VALUE),
                    baseOrder.getOrDefault(right, Integer.MAX_VALUE)
            );
        });

        return ordered.size() <= MAX_SELECTED_SKILLS
                ? List.copyOf(ordered)
                : List.copyOf(ordered.subList(0, MAX_SELECTED_SKILLS));
    }

    private Map<String, Integer> buildAutoSelectionScores(
            String jobDescription,
            List<String> orderedSkills,
            List<String> requiredSkills,
            List<String> preferredSkills
    ) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (String skill : orderedSkills) {
            scores.put(skill, 0);
        }

        for (String skill : requiredSkills) {
            scores.computeIfPresent(skill, (ignored, current) -> current + 80);
        }
        for (String skill : preferredSkills) {
            scores.computeIfPresent(skill, (ignored, current) -> current + 25);
        }

        String normalizedDescription = SkillTextSupport.normalizePlainText(jobDescription);
        if (normalizedDescription == null) {
            return scores;
        }

        for (String line : normalizedDescription.split("\\n+")) {
            List<String> lineSkills = detectCanonicalLineSkills(line);
            if (lineSkills.isEmpty()) {
                continue;
            }

            String normalizedLine = line.toLowerCase(Locale.ROOT);
            int lineWeight = 8;

            if (isSelectionRequiredLine(normalizedLine)) {
                lineWeight += 90;
            }
            if (isSelectionTitleLine(normalizedLine, lineSkills)) {
                lineWeight += 80;
            }
            if (isSelectionTechnologyStackLine(normalizedLine, lineSkills)) {
                lineWeight += 70;
            }
            if (isSelectionResponsibilityLine(normalizedLine)) {
                lineWeight += 28;
            }
            if (isSelectionPreferredLine(normalizedLine)) {
                lineWeight += 20;
            }
            if (lineSkills.size() == 1) {
                lineWeight += 8;
            }

            final int resolvedLineWeight = lineWeight;
            for (String lineSkill : lineSkills) {
                scores.computeIfPresent(lineSkill, (ignored, current) -> current + resolvedLineWeight);
            }
        }

        return scores;
    }

    private List<String> detectCanonicalLineSkills(String line) {
        if (line == null || line.isBlank()) {
            return List.of();
        }

        Set<String> canonicalSkills = new LinkedHashSet<>();
        skillCatalogService.detectSkills(line).forEach(skill -> canonicalSkills.add(skill.canonicalName()));
        return List.copyOf(canonicalSkills);
    }

    private boolean isSelectionRequiredLine(String normalizedLine) {
        return normalizedLine.contains("required")
                || normalizedLine.contains("must have")
                || normalizedLine.contains("must-have")
                || normalizedLine.contains("obligatoire")
                || normalizedLine.contains("indispensable")
                || normalizedLine.contains("necessaire")
                || normalizedLine.contains("nécessaire")
                || normalizedLine.contains("maitrise")
                || normalizedLine.contains("maîtrise")
                || normalizedLine.contains("compétences requises")
                || normalizedLine.contains("competences requises");
    }

    private boolean isSelectionPreferredLine(String normalizedLine) {
        return normalizedLine.contains("nice to have")
                || normalizedLine.contains("plus")
                || normalizedLine.contains("preferred")
                || normalizedLine.contains("apprecie")
                || normalizedLine.contains("apprécie")
                || normalizedLine.contains("souhaite")
                || normalizedLine.contains("bonus");
    }

    private boolean isSelectionTitleLine(String normalizedLine, List<String> lineSkills) {
        if (lineSkills.isEmpty()) {
            return false;
        }

        int wordCount = normalizedLine.trim().isBlank() ? 0 : normalizedLine.trim().split("\\s+").length;
        if (wordCount > 10) {
            return false;
        }

        return normalizedLine.startsWith("developpeur")
                || normalizedLine.startsWith("développeur")
                || normalizedLine.startsWith("ingenieur")
                || normalizedLine.startsWith("ingénieur")
                || normalizedLine.startsWith("developer")
                || normalizedLine.startsWith("software engineer")
                || normalizedLine.startsWith("full-stack")
                || normalizedLine.startsWith("full stack");
    }

    private boolean isSelectionTechnologyStackLine(String normalizedLine, List<String> lineSkills) {
        if (lineSkills.size() < 2) {
            return false;
        }

        int wordCount = normalizedLine.trim().isBlank() ? 0 : normalizedLine.trim().split("\\s+").length;
        if (wordCount <= 18) {
            return true;
        }

        return normalizedLine.contains("environnement technique")
                || normalizedLine.contains("stack")
                || normalizedLine.contains("technologies")
                || normalizedLine.contains("technologie")
                || normalizedLine.contains("outils")
                || normalizedLine.contains("tooling")
                || normalizedLine.contains("tech stack")
                || normalizedLine.contains("(")
                || normalizedLine.contains(",");
    }

    private boolean isSelectionResponsibilityLine(String normalizedLine) {
        return normalizedLine.startsWith("concevoir")
                || normalizedLine.startsWith("développer")
                || normalizedLine.startsWith("developper")
                || normalizedLine.startsWith("implementer")
                || normalizedLine.startsWith("implémenter")
                || normalizedLine.startsWith("build")
                || normalizedLine.startsWith("design")
                || normalizedLine.contains("missions")
                || normalizedLine.contains("responsabilites")
                || normalizedLine.contains("responsabilités");
    }

    private List<String> filterRequestedSelectedSkills(List<String> requestedSelectedSkills, List<String> matchedSkills) {
        if (requestedSelectedSkills == null || requestedSelectedSkills.isEmpty()) {
            return List.of();
        }

        Set<String> matchedKeys = new LinkedHashSet<>();
        for (String matchedSkill : matchedSkills) {
            matchedKeys.add(matchedSkill.toLowerCase(Locale.ROOT));
        }

        List<String> selectedSkills = new ArrayList<>();
        for (String rawSkill : requestedSelectedSkills) {
            String normalized = skillCatalogService.normalizeSkillLabel(rawSkill);
            if (normalized == null) {
                continue;
            }

            String key = normalized.toLowerCase(Locale.ROOT);
            if (!matchedKeys.contains(key) || selectedSkills.contains(normalized)) {
                continue;
            }

            selectedSkills.add(normalized);
            if (selectedSkills.size() == MAX_SELECTED_SKILLS) {
                break;
            }
        }

        return List.copyOf(selectedSkills);
    }

}
