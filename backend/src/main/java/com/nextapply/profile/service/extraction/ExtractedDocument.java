package com.nextapply.profile.service.extraction;

public record ExtractedDocument(
        String mimeType,
        String text
) {
}
