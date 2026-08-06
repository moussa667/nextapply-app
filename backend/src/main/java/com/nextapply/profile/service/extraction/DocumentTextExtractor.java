package com.nextapply.profile.service.extraction;

public interface DocumentTextExtractor {

    ExtractedDocument extract(String originalFileName, byte[] bytes);
}
