package com.nextapply.profile.service.extraction;

import com.nextapply.shared.text.SkillTextSupport;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.xml.sax.SAXException;

@Service
public class TikaDocumentTextExtractor implements DocumentTextExtractor {

    private final Tika tika = new Tika();
    private final AutoDetectParser parser = new AutoDetectParser();

    @Override
    public ExtractedDocument extract(String originalFileName, byte[] bytes) {
        try {
            String mimeType = tika.detect(bytes, originalFileName);

            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, originalFileName);
            BodyContentHandler handler = new BodyContentHandler(-1);
            parser.parse(new ByteArrayInputStream(bytes), handler, metadata, new ParseContext());

            return new ExtractedDocument(mimeType, SkillTextSupport.normalizePlainText(handler.toString()));
        } catch (IOException | SAXException | TikaException exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Unable to extract text from the uploaded CV",
                    exception
            );
        }
    }
}
