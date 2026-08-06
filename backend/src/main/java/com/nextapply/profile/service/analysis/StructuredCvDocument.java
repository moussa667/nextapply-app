package com.nextapply.profile.service.analysis;

import java.util.List;

public record StructuredCvDocument(
        String normalizedText,
        List<CvDocumentSection> sections
) {
}
