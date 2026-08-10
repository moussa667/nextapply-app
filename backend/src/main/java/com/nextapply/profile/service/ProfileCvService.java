package com.nextapply.profile.service;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationSkillAnalysisRepository;
import com.nextapply.profile.config.CvProperties;
import com.nextapply.profile.dto.CvSkillResponse;
import com.nextapply.profile.dto.CreateCvSkillRequest;
import com.nextapply.profile.dto.ProfileCvDetailResponse;
import com.nextapply.profile.dto.ProfileCvSummaryResponse;
import com.nextapply.profile.dto.UpdateCvSkillRequest;
import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.entity.CvAnalysisRun;
import com.nextapply.profile.entity.CvSkill;
import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvAnalysisStatus;
import com.nextapply.profile.repository.CvAnalysisRunRepository;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvSkillRepository;
import com.nextapply.profile.service.analysis.CvAnalysisProvider;
import com.nextapply.profile.service.analysis.CvAnalysisResult;
import com.nextapply.profile.service.analysis.DetectedSkill;
import com.nextapply.profile.service.analysis.SkillCatalogService;
import com.nextapply.profile.service.extraction.DocumentTextExtractor;
import com.nextapply.profile.service.extraction.ExtractedDocument;
import com.nextapply.profile.service.storage.CvStorageService;
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.entity.User;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileCvService {

    private static final List<String> ALLOWED_EXTENSIONS = List.of(".pdf", ".docx");
    private static final List<String> ALLOWED_MIME_TYPES = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private final CandidateCvRepository candidateCvRepository;
    private final CvSkillRepository cvSkillRepository;
    private final CvAnalysisRunRepository cvAnalysisRunRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository;
    private final CvStorageService cvStorageService;
    private final DocumentTextExtractor documentTextExtractor;
    private final CvAnalysisProvider cvAnalysisProvider;
    private final SkillCatalogService skillCatalogService;
    private final CvProperties cvProperties;

    public ProfileCvService(
            CandidateCvRepository candidateCvRepository,
            CvSkillRepository cvSkillRepository,
            CvAnalysisRunRepository cvAnalysisRunRepository,
            ApplicationRepository applicationRepository,
            ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository,
            CvStorageService cvStorageService,
            DocumentTextExtractor documentTextExtractor,
            CvAnalysisProvider cvAnalysisProvider,
            SkillCatalogService skillCatalogService,
            CvProperties cvProperties
    ) {
        this.candidateCvRepository = candidateCvRepository;
        this.cvSkillRepository = cvSkillRepository;
        this.cvAnalysisRunRepository = cvAnalysisRunRepository;
        this.applicationRepository = applicationRepository;
        this.applicationSkillAnalysisRepository = applicationSkillAnalysisRepository;
        this.cvStorageService = cvStorageService;
        this.documentTextExtractor = documentTextExtractor;
        this.cvAnalysisProvider = cvAnalysisProvider;
        this.skillCatalogService = skillCatalogService;
        this.cvProperties = cvProperties;
    }

    @Transactional
    public ProfileCvDetailResponse upload(User currentUser, MultipartFile file, String displayName) {
        validateFile(file);

        byte[] bytes = readBytes(file);
        String originalFileName = file.getOriginalFilename() == null ? "cv" : file.getOriginalFilename().trim();
        String storageKey = cvStorageService.store(currentUser, UUID.randomUUID(), originalFileName, bytes);
        CandidateCv cv = new CandidateCv();
        cv.setUser(currentUser);
        cv.setDisplayName(resolveDisplayName(displayName, originalFileName));
        cv.setOriginalFileName(originalFileName);
        cv.setMimeType(file.getContentType() == null ? "application/octet-stream" : file.getContentType());
        cv.setFileSize(file.getSize());
        cv.setStorageKey(storageKey);
        cv.setAnalysisStatus(CvAnalysisStatus.PENDING);
        cv.setDefaultCv(candidateCvRepository.countByUser(currentUser) == 0);

        CandidateCv savedCv;
        try {
            savedCv = candidateCvRepository.saveAndFlush(cv);
        } catch (RuntimeException exception) {
            deleteStoredFileQuietly(storageKey);
            throw exception;
        }

        if (savedCv.isDefaultCv()) {
            candidateCvRepository.clearDefaultFlagForUserExcept(currentUser, savedCv.getId());
        }

        analyzeStoredCv(savedCv, bytes, false);
        return ProfileCvDetailResponse.from(savedCv);
    }

    @Transactional
    public List<ProfileCvSummaryResponse> list(User currentUser) {
        return candidateCvRepository.findAllByUserOrderByDefaultCvDescCreatedAtDesc(currentUser)
                .stream()
                .map(ProfileCvSummaryResponse::from)
                .toList();
    }

    @Transactional
    public ProfileCvDetailResponse getDetail(User currentUser, UUID cvId) {
        CandidateCv cv = findOwnedCv(currentUser, cvId);
        refreshSkills(cv);
        return ProfileCvDetailResponse.from(cv);
    }

    @Transactional
    public void delete(User currentUser, UUID cvId) {
        CandidateCv cv = findOwnedCv(currentUser, cvId);
        List<Application> affectedApplications = applicationRepository.findAllByUserAndSelectedCv(currentUser, cv);
        for (Application application : affectedApplications) {
            application.setSelectedCv(null);
            application.setRelevantSkills(List.of());
            applicationSkillAnalysisRepository.deleteByApplication(application);
        }

        applicationSkillAnalysisRepository.deleteAllByCv(cv);
        cvSkillRepository.deleteAllByCv(cv);
        candidateCvRepository.delete(cv);
        candidateCvRepository.flush();
        deleteStoredFileQuietly(cv.getStorageKey());

        if (cv.isDefaultCv()) {
            candidateCvRepository.findFirstByUserOrderByCreatedAtAsc(currentUser).ifPresent(nextDefault -> {
                nextDefault.setDefaultCv(true);
                candidateCvRepository.save(nextDefault);
                candidateCvRepository.clearDefaultFlagForUserExcept(currentUser, nextDefault.getId());
            });
        }
    }

    @Transactional
    public ProfileCvDetailResponse makeDefault(User currentUser, UUID cvId) {
        CandidateCv cv = findOwnedCv(currentUser, cvId);
        // Clear every other CV's default flag first so at most one row has is_default = true
        // at any point, satisfying the uq_candidate_cvs_default_per_user partial unique index.
        candidateCvRepository.clearDefaultFlagForUserExcept(currentUser, cv.getId());
        cv.setDefaultCv(true);
        candidateCvRepository.saveAndFlush(cv);
        refreshSkills(cv);
        return ProfileCvDetailResponse.from(cv);
    }

    @Transactional
    public ProfileCvDetailResponse reanalyze(User currentUser, UUID cvId) {
        CandidateCv cv = findOwnedCv(currentUser, cvId);
        byte[] bytes = cvStorageService.read(cv.getStorageKey());
        analyzeStoredCv(cv, bytes, true);
        return ProfileCvDetailResponse.from(cv);
    }

    @Transactional
    public CvSkillResponse addManualSkill(User currentUser, UUID cvId, CreateCvSkillRequest request) {
        CandidateCv cv = findOwnedCv(currentUser, cvId);
        refreshSkills(cv);

        String canonicalName = normalizeSkillLabel(request.displayName());
        for (CvSkill existingSkill : cv.getSkills()) {
            if (existingSkill.getCanonicalName().equalsIgnoreCase(canonicalName)) {
                boolean wasManuallyAdded = existingSkill.isManuallyAdded();
                boolean wasVerified = existingSkill.isVerified();
                if (!wasManuallyAdded && !wasVerified) {
                    recordSuggestedSkillVerification(existingSkill, true);
                }
                existingSkill.setDisplayName(request.displayName().trim());
                existingSkill.setRawName(request.displayName().trim());
                existingSkill.setManuallyAdded(true);
                existingSkill.setVerified(true);
                existingSkill.setEvidenceExcerpt(null);
                existingSkill.setConfidence(null);
                existingSkill.setCategory(existingSkill.getCategory() == null ? CvSkillCategory.OTHER : existingSkill.getCategory());
                existingSkill.setSourceSection(null);
                existingSkill.setSourceSectionLabel(null);
                existingSkill.setExtractionProvider("manual");
                return CvSkillResponse.from(cvSkillRepository.saveAndFlush(existingSkill));
            }
        }

        CvSkill skill = new CvSkill();
        skill.setCv(cv);
        skill.setCanonicalName(canonicalName);
        skill.setDisplayName(request.displayName().trim());
        skill.setRawName(request.displayName().trim());
        skill.setCategory(CvSkillCategory.OTHER);
        skill.setVerified(true);
        skill.setManuallyAdded(true);
        skill.setExtractionProvider("manual");
        CvSkill savedSkill = cvSkillRepository.saveAndFlush(skill);
        recordManualSkillAdded(cv);
        return CvSkillResponse.from(savedSkill);
    }

    @Transactional
    public CvSkillResponse updateSkill(User currentUser, UUID cvId, UUID skillId, UpdateCvSkillRequest request) {
        CvSkill skill = cvSkillRepository.findByIdAndCv_IdAndCv_User(skillId, cvId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "CV skill not found"));

        if (request.displayName() != null && !request.displayName().isBlank()) {
            skill.setDisplayName(request.displayName().trim());
            skill.setRawName(request.displayName().trim());
            if (skill.isManuallyAdded()) {
                skill.setCanonicalName(normalizeSkillLabel(request.displayName()));
            }
        }

        if (request.verified() != null) {
            recordSuggestedSkillVerification(skill, request.verified());
            skill.setVerified(request.verified());
        }

        return CvSkillResponse.from(cvSkillRepository.saveAndFlush(skill));
    }

    @Transactional
    public void deleteSkill(User currentUser, UUID cvId, UUID skillId) {
        CvSkill skill = cvSkillRepository.findByIdAndCv_IdAndCv_User(skillId, cvId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "CV skill not found"));
        recordSuggestedSkillDeletion(skill);
        cvSkillRepository.delete(skill);
    }

    private CandidateCv findOwnedCv(User currentUser, UUID cvId) {
        return candidateCvRepository.findByIdAndUser(cvId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "CV not found"));
    }

    private void analyzeStoredCv(CandidateCv cv, byte[] bytes, boolean reanalysis) {
        cv.setAnalysisStatus(CvAnalysisStatus.ANALYZING);
        cv.setAnalysisError(null);
        candidateCvRepository.saveAndFlush(cv);

        try {
            ExtractedDocument extractedDocument = documentTextExtractor.extract(cv.getOriginalFileName(), bytes);
            validateMimeType(extractedDocument.mimeType(), cv.getOriginalFileName());

            cv.setMimeType(extractedDocument.mimeType());
            cv.setExtractedText(extractedDocument.text());

            CvAnalysisResult analysisResult = cvAnalysisProvider.analyze(extractedDocument.text());
            SkillMergeOutcome mergeOutcome = mergeDetectedSkills(cv, analysisResult.detectedSkills());
            CvAnalysisRun analysisRun = createSuccessfulAnalysisRun(cv, analysisResult, mergeOutcome, reanalysis);

            cv.setAnalysisStatus(CvAnalysisStatus.ANALYZED);
            cv.setAnalysisError(null);
            cv.setAnalyzedAt(Instant.now());
            cv.setLastAnalysisRun(analysisRun);
            candidateCvRepository.saveAndFlush(cv);
            refreshSkills(cv);
        } catch (ResponseStatusException exception) {
            cv.setAnalysisStatus(CvAnalysisStatus.FAILED);
            cv.setAnalysisError(toUserFacingAnalysisError(exception.getReason()));
            cv.setAnalyzedAt(null);
            candidateCvRepository.saveAndFlush(cv);
            refreshSkills(cv);
        }
    }

    private SkillMergeOutcome mergeDetectedSkills(CandidateCv cv, List<DetectedSkill> detectedSkills) {
        List<CvSkill> existingSkills = cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv);
        Map<String, CvSkill> preservedManualSkills = new LinkedHashMap<>();
        Map<String, CvSkill> preservedDetectedSkills = new LinkedHashMap<>();

        for (CvSkill skill : existingSkills) {
            if (skill.isManuallyAdded()) {
                preservedManualSkills.putIfAbsent(skill.getCanonicalName().toLowerCase(Locale.ROOT), skill);
            } else {
                preservedDetectedSkills.putIfAbsent(skill.getCanonicalName().toLowerCase(Locale.ROOT), skill);
            }
        }

        cvSkillRepository.deleteAllByCv(cv);

        List<CvSkill> nextSkills = new ArrayList<>(preservedManualSkills.values());
        int proposedSkillCount = 0;
        int confirmedSuggestedSkillCount = 0;
        for (DetectedSkill detectedSkill : detectedSkills) {
            if (detectedSkill.evidenceExcerpt() == null || detectedSkill.evidenceExcerpt().isBlank()) {
                continue;
            }

            String key = detectedSkill.canonicalName().toLowerCase(Locale.ROOT);
            if (preservedManualSkills.containsKey(key)) {
                continue;
            }

            CvSkill existingDetected = preservedDetectedSkills.get(key);
            CvSkill cvSkill = new CvSkill();
            cvSkill.setCv(cv);
            cvSkill.setCanonicalName(detectedSkill.canonicalName());
            cvSkill.setDisplayName(detectedSkill.displayName());
            cvSkill.setRawName(detectedSkill.rawName());
            cvSkill.setEvidenceExcerpt(detectedSkill.evidenceExcerpt());
            cvSkill.setConfidence(detectedSkill.confidence());
            cvSkill.setCategory(detectedSkill.category());
            cvSkill.setSourceSection(detectedSkill.sourceSection());
            cvSkill.setSourceSectionLabel(detectedSkill.sourceSectionLabel());
            cvSkill.setExtractionProvider(detectedSkill.provider());
            cvSkill.setVerified(existingDetected != null && existingDetected.isVerified());
            cvSkill.setManuallyAdded(false);
            nextSkills.add(cvSkill);
            proposedSkillCount += 1;
            if (cvSkill.isVerified()) {
                confirmedSuggestedSkillCount += 1;
            }
        }

        cvSkillRepository.saveAll(nextSkills);
        return new SkillMergeOutcome(proposedSkillCount, confirmedSuggestedSkillCount);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a PDF or DOCX file");
        }

        if (file.getSize() > cvProperties.getMaxFileSizeBytes()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded CV is too large");
        }

        validateExtension(file.getOriginalFilename());
    }

    private void validateExtension(String originalFileName) {
        String lowerCase = originalFileName == null ? "" : originalFileName.toLowerCase(Locale.ROOT);
        if (ALLOWED_EXTENSIONS.stream().noneMatch(lowerCase::endsWith)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF and DOCX files are supported");
        }
    }

    private void validateMimeType(String mimeType, String originalFileName) {
        validateExtension(originalFileName);
        if (mimeType == null || ALLOWED_MIME_TYPES.stream().noneMatch(allowed -> allowed.equalsIgnoreCase(mimeType))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported CV file type");
        }
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded CV", exception);
        }
    }

    private String resolveDisplayName(String displayName, String originalFileName) {
        String normalized = SkillTextSupport.normalizePlainText(displayName);
        if (normalized != null) {
            return normalized.length() > 150 ? normalized.substring(0, 150).trim() : normalized;
        }

        String fallback = originalFileName.replaceFirst("\\.[^.]+$", "").trim();
        if (fallback.isBlank()) {
            fallback = "Mon CV";
        }
        return fallback.length() > 150 ? fallback.substring(0, 150).trim() : fallback;
    }

    private String normalizeSkillLabel(String rawSkill) {
        String normalized = skillCatalogService.normalizeSkillLabel(rawSkill);
        if (normalized == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Skill label is required");
        }
        return normalized;
    }

    private String toUserFacingAnalysisError(String reason) {
        if (reason == null || reason.isBlank()) {
            return "Analysis failed. Please try again.";
        }

        return reason.length() > 300 ? reason.substring(0, 300).trim() : reason;
    }

    private void refreshSkills(CandidateCv cv) {
        List<CvSkill> reloadedSkills = cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv);
        cv.getSkills().clear();
        cv.getSkills().addAll(reloadedSkills);
    }

    private CvAnalysisRun createSuccessfulAnalysisRun(
            CandidateCv cv,
            CvAnalysisResult analysisResult,
            SkillMergeOutcome mergeOutcome,
            boolean reanalysis
    ) {
        CvAnalysisRun analysisRun = new CvAnalysisRun();
        analysisRun.setCv(cv);
        analysisRun.setUser(cv.getUser());
        analysisRun.setAnalysisProvider(analysisResult.provider());
        analysisRun.setAnalysisVersion(analysisResult.version());
        analysisRun.setSuccessful(true);
        analysisRun.setReanalysis(reanalysis);
        analysisRun.setProposedSkillCount(mergeOutcome.proposedSkillCount());
        analysisRun.setConfirmedSkillCount(mergeOutcome.confirmedSuggestedSkillCount());
        analysisRun.setRejectedSkillCount(0);
        analysisRun.setManualSkillCount(0);
        analysisRun.setCompletedAt(Instant.now());
        return cvAnalysisRunRepository.save(analysisRun);
    }

    private void recordManualSkillAdded(CandidateCv cv) {
        CvAnalysisRun analysisRun = cv.getLastAnalysisRun();
        if (analysisRun == null || cv.getAnalysisStatus() != CvAnalysisStatus.ANALYZED) {
            return;
        }

        analysisRun.incrementManualSkillCount();
        cvAnalysisRunRepository.save(analysisRun);
    }

    private void recordSuggestedSkillVerification(CvSkill skill, boolean nextVerified) {
        if (skill.isManuallyAdded() || skill.isVerified() == nextVerified) {
            return;
        }

        CandidateCv cv = skill.getCv();
        CvAnalysisRun analysisRun = cv.getLastAnalysisRun();
        if (analysisRun == null || !analysisRun.isSuccessful()) {
            return;
        }

        analysisRun.adjustConfirmedSkillCount(nextVerified ? 1 : -1);
        cvAnalysisRunRepository.save(analysisRun);
    }

    private void recordSuggestedSkillDeletion(CvSkill skill) {
        if (skill.isManuallyAdded()) {
            return;
        }

        CandidateCv cv = skill.getCv();
        CvAnalysisRun analysisRun = cv.getLastAnalysisRun();
        if (analysisRun == null || !analysisRun.isSuccessful()) {
            return;
        }

        if (skill.isVerified()) {
            analysisRun.adjustConfirmedSkillCount(-1);
        }
        analysisRun.incrementRejectedSkillCount();
        cvAnalysisRunRepository.save(analysisRun);
    }

    private void deleteStoredFileQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }

        try {
            cvStorageService.delete(storageKey);
        } catch (ResponseStatusException ignored) {
            // Repository cleanup already succeeded; missing file should not block deletion.
        }
    }

    private record SkillMergeOutcome(
            int proposedSkillCount,
            int confirmedSuggestedSkillCount
    ) {
    }
}
