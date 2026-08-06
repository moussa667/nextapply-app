package com.nextapply.integration;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextapply.auth.dto.AuthResponse;
import com.nextapply.auth.service.AuthNotificationService;
import com.nextapply.profile.service.analysis.CvAnalysisProvider;
import com.nextapply.profile.service.analysis.CvAnalysisResult;
import com.nextapply.profile.service.extraction.DocumentTextExtractor;
import com.nextapply.profile.service.extraction.ExtractedDocument;
import com.nextapply.support.AbstractIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class ProfileCvUploadIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private AuthNotificationService authNotificationService;

    @MockitoBean
    private DocumentTextExtractor documentTextExtractor;

    @MockitoBean
    private CvAnalysisProvider cvAnalysisProvider;

    @Test
    void authenticatedUserCanUploadCv() throws Exception {
        String email = uniqueEmail("cv-upload");
        AuthResponse auth = registerUser(email, "demo-pass-123");

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.pdf",
                "application/pdf",
                "PDF bytes".getBytes()
        );

        when(documentTextExtractor.extract(anyString(), any(byte[].class)))
                .thenReturn(new ExtractedDocument("application/pdf", "Java Spring"));
        when(cvAnalysisProvider.analyze(anyString()))
                .thenReturn(new CvAnalysisResult("deterministic", "v1", List.of()));

        mockMvc.perform(
                        MockMvcRequestBuilders.multipart("/api/v1/profile/cvs")
                                .file(file)
                                .param("displayName", "Mon CV")
                                .header("Authorization", bearer(auth.accessToken()))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayName").value("Mon CV"))
                .andExpect(jsonPath("$.originalFileName").value("resume.pdf"));
    }
}
