package com.ats.platform.resume.service;

import com.ats.platform.common.exception.BadRequestException;
import com.ats.platform.resume.ResumeProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final ResumeProperties resumeProperties;

    public String store(MultipartFile file, UUID candidateProfileId) {
        validate(file);

        String extension = extensionOf(file.getOriginalFilename());
        String storedFileName = UUID.randomUUID() + "." + extension;

        try {
            Path candidateDir = Path.of(resumeProperties.storagePath(), candidateProfileId.toString()).normalize();
            Files.createDirectories(candidateDir);
            Path target = candidateDir.resolve(storedFileName).normalize();

            if (!target.startsWith(candidateDir)) {
                throw new BadRequestException("Invalid file name");
            }

            file.transferTo(target);
            return target.toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store resume file", e);
        }
    }

    public Resource load(String storagePath) {
        try {
            Path path = Path.of(storagePath).normalize();
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new BadRequestException("Resume file is no longer available");
            }
            return resource;
        } catch (java.net.MalformedURLException e) {
            throw new BadRequestException("Resume file is no longer available");
        }
    }

    public byte[] readBytes(String storagePath) {
        try {
            return Files.readAllBytes(Path.of(storagePath));
        } catch (IOException e) {
            throw new BadRequestException("Resume file is no longer available");
        }
    }

    public void delete(String storagePath) {
        try {
            Files.deleteIfExists(Path.of(storagePath));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to delete resume file", e);
        }
    }

    private void validate(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("Resume file must not be empty");
        }

        long maxBytes = resumeProperties.maxSizeMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Resume file exceeds the maximum allowed size of " + resumeProperties.maxSizeMb() + "MB");
        }

        String extension = extensionOf(file.getOriginalFilename());
        if (resumeProperties.allowedExtensions().stream().noneMatch(ext -> ext.equalsIgnoreCase(extension))) {
            throw new BadRequestException("Unsupported file type. Allowed types: " + String.join(", ", resumeProperties.allowedExtensions()));
        }
    }

    private String extensionOf(String originalFilename) {
        String cleaned = StringUtils.cleanPath(originalFilename == null ? "" : originalFilename);
        int dotIndex = cleaned.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == cleaned.length() - 1) {
            throw new BadRequestException("File must have a valid extension");
        }
        return cleaned.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }
}
