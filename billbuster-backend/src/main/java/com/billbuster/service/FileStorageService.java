package com.billbuster.service;

import com.billbuster.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Saves uploaded bill photos/PDFs to disk under uploads/<userId>/. */
@Service
public class FileStorageService {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "pdf");

    private final Path root;

    public FileStorageService(@Value("${billbuster.upload-dir}") String uploadDir) throws IOException {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public Path save(MultipartFile file, Long userId) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Please choose a file to upload");

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(ext)) throw ApiException.badRequest("Only JPG, PNG or PDF bills are allowed");

        try {
            Path dir = root.resolve(String.valueOf(userId));
            Files.createDirectories(dir);
            // Random file name: never trust the user's file name
            Path target = dir.resolve(UUID.randomUUID() + "." + ext);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (IOException e) {
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the file");
        }
    }

    public void deleteQuietly(String path) {
        if (path == null) return;
        try {
            Path p = Path.of(path).toAbsolutePath().normalize();
            if (p.startsWith(root)) Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // File cleanup is best-effort
        }
    }
}
