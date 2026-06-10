package com.residentportal.service;

import com.residentportal.model.AppUser;
import com.residentportal.model.UserDocument;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentStorageService {
    private final Path root;

    public DocumentStorageService(@Value("${portal.storage.document-root}") String documentRoot) throws IOException {
        this.root = Path.of(documentRoot).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String store(AppUser user, MultipartFile file) throws IOException {
        String safeName = sanitize(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + "-" + safeName;
        Path userDirectory = root.resolve(String.valueOf(user.getId())).normalize();
        Files.createDirectories(userDirectory);

        Path target = userDirectory.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Invalid document storage path");
        }

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        }

        return root.relativize(target).toString().replace('\\', '/');
    }

    public Resource load(UserDocument document) throws IOException {
        Path file = root.resolve(document.getStoragePath()).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new IOException("Document file is not available");
        }
        return new UrlResource(file.toUri());
    }

    public void delete(UserDocument document) {
        if (document.getStoragePath() == null || document.getStoragePath().isBlank()) {
            return;
        }
        try {
            Path file = root.resolve(document.getStoragePath()).normalize();
            if (file.startsWith(root)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException ignored) {
            // Orphan cleanup should not block a replacement upload.
        }
    }

    public Path root() {
        return root;
    }

    private String sanitize(String fileName) {
        String cleaned = fileName == null ? "document" : Path.of(fileName).getFileName().toString();
        cleaned = cleaned.replaceAll("[^A-Za-z0-9._-]", "_");
        if (cleaned.isBlank()) {
            return "document";
        }
        return cleaned;
    }
}
