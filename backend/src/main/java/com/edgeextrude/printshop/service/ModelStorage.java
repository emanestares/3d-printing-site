package com.edgeextrude.printshop.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction over where uploaded STL/OBJ files live. Two implementations:
 * {@link SupabaseStorageService} (production, S3-compatible) and
 * {@link LocalFileStorageService} (local dev, no external account needed).
 */
public interface ModelStorage {

    String upload(MultipartFile file, Long ownerId);

    String presignedDownloadUrl(String key);
}
