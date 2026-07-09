package com.edgeextrude.printshop.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;

/**
 * Local-dev-only file server standing in for Supabase Storage's presigned URLs. The URL itself is
 * an unguessable UUID-based key, which is an adequate tradeoff for local testing but NOT how
 * production access control works (that's real presigned S3 URLs — see SupabaseStorageService).
 */
@RestController
@Profile("local")
public class LocalModelFileController {

    private final Path storageDir;

    public LocalModelFileController(@Value("${app.storage.local-dir}") String localDir) {
        this.storageDir = Path.of(localDir).toAbsolutePath().normalize();
    }

    @GetMapping("/api/models/raw/{key:.+}")
    public ResponseEntity<Resource> serve(@PathVariable String key) {
        Path path = storageDir.resolve(key).normalize();
        if (!path.startsWith(storageDir) || !path.toFile().isFile()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(path));
    }
}
