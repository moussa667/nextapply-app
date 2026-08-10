package com.nextapply.profile.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationSkillAnalysisRepository;
import com.nextapply.profile.config.CvProperties;
import com.nextapply.profile.dto.ProfileCvDetailResponse;
import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.entity.CvAnalysisRun;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvAnalysisRunRepository;
import com.nextapply.profile.repository.CvSkillRepository;
import com.nextapply.profile.service.analysis.CvAnalysisProvider;
import com.nextapply.profile.service.analysis.CvAnalysisResult;
import com.nextapply.profile.service.analysis.SkillCatalogService;
import com.nextapply.profile.service.extraction.DocumentTextExtractor;
import com.nextapply.profile.service.extraction.ExtractedDocument;
import com.nextapply.profile.service.storage.CvStorageService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ProfileCvServiceTest {

    @Mock
    private CandidateCvRepository candidateCvRepository;

    @Mock
    private CvSkillRepository cvSkillRepository;

    @Mock
    private CvAnalysisRunRepository cvAnalysisRunRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationSkillAnalysisRepository applicationSkillAnalysisRepository;

    @Mock
    private CvStorageService cvStorageService;

    @Mock
    private DocumentTextExtractor documentTextExtractor;

    @Mock
    private CvAnalysisProvider cvAnalysisProvider;

    @Mock
    private SkillCatalogService skillCatalogService;

    private ProfileCvService profileCvService;

    @BeforeEach
    void setUp() {
        CvProperties cvProperties = new CvProperties();
        cvProperties.setMaxFileSizeBytes(10_000_000L);
        cvProperties.getStorage().setLocalRoot("/tmp/nextapply-test-cvs");

        profileCvService = new ProfileCvService(
                candidateCvRepository,
                cvSkillRepository,
                cvAnalysisRunRepository,
                applicationRepository,
                applicationSkillAnalysisRepository,
                cvStorageService,
                documentTextExtractor,
                cvAnalysisProvider,
                skillCatalogService,
                cvProperties
        );
    }

    @Test
    void uploadStoresFileBeforePersistingCvRow() {
        User user = new User();
        user.setId(UUID.randomUUID());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "CV_Moussa_Bouare_DotNet.pdf",
                "application/pdf",
                "sample cv".getBytes()
        );

        when(candidateCvRepository.countByUser(user)).thenReturn(0L);
        when(cvStorageService.store(any(User.class), any(UUID.class), any(String.class), any(byte[].class)))
                .thenReturn("user-id/uploaded-cv.pdf");
        when(candidateCvRepository.saveAndFlush(any(CandidateCv.class))).thenAnswer(invocation -> {
            CandidateCv cv = invocation.getArgument(0);
            if (cv.getId() == null) {
                cv.setId(UUID.randomUUID());
            }
            if (cv.getCreatedAt() == null) {
                cv.setCreatedAt(Instant.now());
            }
            cv.setUpdatedAt(Instant.now());
            return cv;
        });
        when(documentTextExtractor.extract(any(String.class), any(byte[].class)))
                .thenReturn(new ExtractedDocument("application/pdf", "Java Spring Boot PostgreSQL"));
        when(cvAnalysisProvider.analyze(any(String.class)))
                .thenReturn(new CvAnalysisResult("deterministic", "v1", List.of()));
        when(cvAnalysisRunRepository.save(any(CvAnalysisRun.class))).thenAnswer(invocation -> {
            CvAnalysisRun analysisRun = invocation.getArgument(0);
            if (analysisRun.getId() == null) {
                analysisRun.setId(UUID.randomUUID());
            }
            return analysisRun;
        });
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(any(CandidateCv.class)))
                .thenReturn(List.of());

        ProfileCvDetailResponse response = profileCvService.upload(user, file, "CV Moussa");

        assertNotNull(response.id());
        assertEquals("CV Moussa", response.displayName());
        ArgumentCaptor<CandidateCv> cvCaptor = ArgumentCaptor.forClass(CandidateCv.class);
        verify(candidateCvRepository, atLeastOnce()).saveAndFlush(cvCaptor.capture());
        assertEquals("user-id/uploaded-cv.pdf", cvCaptor.getAllValues().getFirst().getStorageKey());
    }

    @Test
    void makeDefaultClearsOtherDefaultsBeforeFlushingNewDefault() {
        User user = new User();
        user.setId(UUID.randomUUID());

        UUID cvId = UUID.randomUUID();
        CandidateCv cv = new CandidateCv();
        cv.setId(cvId);
        cv.setUser(user);

        when(candidateCvRepository.findByIdAndUser(cvId, user)).thenReturn(Optional.of(cv));
        when(candidateCvRepository.saveAndFlush(any(CandidateCv.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cvSkillRepository.findAllByCvOrderByManuallyAddedDescVerifiedDescDisplayNameAsc(cv)).thenReturn(List.of());

        profileCvService.makeDefault(user, cvId);

        assertEquals(Boolean.TRUE, cv.isDefaultCv());

        // Regression guard: the other CVs' default flag must be cleared BEFORE the new
        // default is flushed, otherwise two rows briefly have is_default = true and the
        // uq_candidate_cvs_default_per_user partial unique index rejects the flush.
        InOrder order = inOrder(candidateCvRepository);
        order.verify(candidateCvRepository).clearDefaultFlagForUserExcept(eq(user), eq(cvId));
        order.verify(candidateCvRepository).saveAndFlush(cv);
    }

    @Test
    void uploadDeletesStoredFileWhenDatabaseInsertFails() {
        User user = new User();
        user.setId(UUID.randomUUID());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "CV_Moussa_Bouare_DotNet.pdf",
                "application/pdf",
                "sample cv".getBytes()
        );

        when(candidateCvRepository.countByUser(user)).thenReturn(0L);
        when(cvStorageService.store(any(User.class), any(UUID.class), any(String.class), any(byte[].class)))
                .thenReturn("user-id/uploaded-cv.pdf");
        when(candidateCvRepository.saveAndFlush(any(CandidateCv.class)))
                .thenThrow(new DataIntegrityViolationException("insert failed"));

        assertThrows(DataIntegrityViolationException.class, () -> profileCvService.upload(user, file, "CV Moussa"));

        verify(cvStorageService).delete("user-id/uploaded-cv.pdf");
    }
}
