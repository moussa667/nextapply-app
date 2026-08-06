package com.nextapply.profile.service.storage;

import com.nextapply.users.entity.User;
import java.util.UUID;

public interface CvStorageService {

    String store(User user, UUID cvId, String originalFileName, byte[] bytes);

    byte[] read(String storageKey);

    void delete(String storageKey);
}
