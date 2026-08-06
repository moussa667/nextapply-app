package com.nextapply.profile.service.storage;

import com.nextapply.profile.config.CvProperties;
import com.nextapply.users.entity.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LocalCvStorageService implements CvStorageService {

    private final Path rootPath;

    public LocalCvStorageService(CvProperties properties) {
        this.rootPath = Path.of(properties.getStorage().getLocalRoot()).normalize().toAbsolutePath();
    }

    @Override
    public String store(User user, UUID cvId, String originalFileName, byte[] bytes) {
        String extension = resolveExtension(originalFileName);
        String storageKey = user.getId() + "/" + cvId + extension;
        Path targetPath = resolveStoragePath(storageKey);

        try {
            Files.createDirectories(targetPath.getParent());
            Files.write(targetPath, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return storageKey;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store CV file", exception);
        }
    }

    @Override
    public byte[] read(String storageKey) {
        Path targetPath = resolveStoragePath(storageKey);

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stored CV file not found", exception);
        }
    }

    @Override
    public void delete(String storageKey) {
        Path targetPath = resolveStoragePath(storageKey);

        try {
            Files.deleteIfExists(targetPath);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to delete stored CV file",
                    exception
            );
        }
    }

    private Path resolveStoragePath(String storageKey) {
        Path resolved = rootPath.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid storage key");
        }
        return resolved;
    }

    private String resolveExtension(String originalFileName) {
        if (originalFileName == null) {
            return ".bin";
        }

        String lowerCase = originalFileName.toLowerCase(Locale.ROOT);
        if (lowerCase.endsWith(".pdf")) {
            return ".pdf";
        }
        if (lowerCase.endsWith(".docx")) {
            return ".docx";
        }
        return ".bin";
    }
}
