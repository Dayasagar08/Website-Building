package com.residentportal.service;

import com.residentportal.model.MaintenancePhoto;
import com.residentportal.model.MaintenanceRequest;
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
public class MaintenancePhotoStorageService {
    private final Path root;

    public MaintenancePhotoStorageService(@Value("${portal.storage.maintenance-photo-root}") String photoRoot)
            throws IOException {
        this.root = Path.of(photoRoot).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String store(MaintenanceRequest request, MultipartFile file) throws IOException {
        String safeName = sanitize(file.getOriginalFilename());
        String storedName = UUID.randomUUID() + "-" + safeName;
        String requestFolder = request.getId() == null ? "pending" : String.valueOf(request.getId());
        Path requestDirectory = root.resolve(requestFolder).normalize();
        Files.createDirectories(requestDirectory);
        Path target = requestDirectory.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Invalid photo storage path");
        }
        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return root.relativize(target).toString().replace('\\', '/');
    }

    public Resource load(MaintenancePhoto photo) throws IOException {
        Path file = root.resolve(photo.getStoragePath()).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new IOException("Maintenance photo is not available");
        }
        return new UrlResource(file.toUri());
    }

    private String sanitize(String fileName) {
        String cleaned = fileName == null ? "photo" : Path.of(fileName).getFileName().toString();
        cleaned = cleaned.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isBlank() ? "photo" : cleaned;
    }
}
