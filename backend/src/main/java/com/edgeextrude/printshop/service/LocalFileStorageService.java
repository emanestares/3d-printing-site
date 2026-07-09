package com.edgeextrude.printshop.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Local-dev storage backend — writes uploaded files to disk instead of Supabase Storage, so the
 * app can run end-to-end with zero external accounts (see application-local.properties).
 * Not used in production; served back by {@link com.edgeextrude.printshop.controller.LocalModelFileController}.
 */
@Service
@Profile("local")
public class LocalFileStorageService implements ModelStorage {

    private final Path storageDir;
    private final String baseUrl;

    public LocalFileStorageService(@Value("${app.storage.local-dir}") String localDir,
                                    @Value("${app.local-base-url}") String baseUrl) {
        this.storageDir = Path.of(localDir).toAbsolutePath().normalize();
        this.baseUrl = baseUrl;
        try {
            Files.createDirectories(storageDir);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create local storage directory: " + storageDir, e);
        }
    }

    @Override
    public String upload(MultipartFile file, Long ownerId) {
        String extension = extractExtension(file.getOriginalFilename());
        String key = "%d-%s.%s".formatted(ownerId, UUID.randomUUID(), extension);

        try {
            file.transferTo(storageDir.resolve(key));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store model file locally", e);
        }

        return key;
    }

    @Override
    public String presignedDownloadUrl(String key) {
        return baseUrl + "/api/models/raw/" + key;
    }

    private String extractExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new IllegalArgumentException("File must have an .stl or .obj extension");
        }
        String ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase();
        if (!ext.equals("stl") && !ext.equals("obj")) {
            throw new IllegalArgumentException("Only .stl and .obj files are supported");
        }
        return ext;
    }
}
