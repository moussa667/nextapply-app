package com.nextapply.profile.service.analysis;

public interface CvAnalysisProvider {

    CvAnalysisResult analyze(String extractedText);
}
