package com.nextroundprep.document.service;

import com.nextroundprep.common.exception.PayloadTooLargeException;
import com.nextroundprep.common.exception.UnsupportedFormatException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.config.StorageProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Writes an upload to disk and hands back where it went.
 *
 * <p>Files live outside the database under {@code nrp.storage.directory},
 * partitioned by upload date so a directory never grows to the point where
 * listing it is a problem.
 *
 * <p>Three rules about the stored name, all of which exist because the
 * original filename is attacker-controlled:
 *
 * <ul>
 *   <li>the stored name is a generated UUID, never the uploaded name, so a
 *       name like {@code ../../etc/passwd} or {@code CON} cannot steer the
 *       write;
 *   <li>the original name is kept only as a display label, truncated to what
 *       the column holds;
 *   <li>the resolved path is checked to be inside the storage root before
 *       anything is written, as a second line of defence.
 * </ul>
 */
@Service
public class DocumentStorageService {

    private final StorageProperties properties;

    public DocumentStorageService(StorageProperties properties) {
        this.properties = properties;
    }

    /** A file read into memory, validated, with its digest and stored location. */
    public record StoredFile(
            byte[] content, String storagePath, String sha256, String originalFilename, long size) {}

    /**
     * Validates and stores an upload.
     *
     * @throws ValidationException when the file is empty
     * @throws PayloadTooLargeException when it exceeds {@code nrp.storage.max-file-size-mb}
     * @throws UnsupportedFormatException when its declared type is not allowlisted
     */
    public StoredFile store(MultipartFile file, String subdirectory) {
        if (file == null || file.isEmpty()) {
            throw ValidationException.field("file", "A file is required");
        }
        if (file.getSize() > properties.getMaxFileSizeBytes()) {
            throw new PayloadTooLargeException(
                    "The file exceeds the " + properties.getMaxFileSizeMb() + " MB upload limit");
        }
        requireAllowedContentType(file.getContentType());

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
        // Re-checked against the actual bytes: getSize() reports what the
        // client declared in the multipart headers.
        if (content.length > properties.getMaxFileSizeBytes()) {
            throw new PayloadTooLargeException(
                    "The file exceeds the " + properties.getMaxFileSizeMb() + " MB upload limit");
        }

        Path root = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path directory = root.resolve(subdirectory).resolve(LocalDate.now().toString()).normalize();
        if (!directory.startsWith(root)) {
            throw new IllegalStateException("Resolved storage path escapes the storage root");
        }

        Path target = directory.resolve(UUID.randomUUID() + extensionOf(file.getOriginalFilename()));
        try {
            Files.createDirectories(directory);
            Files.write(target, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store the uploaded file", e);
        }

        return new StoredFile(
                content,
                root.relativize(target).toString().replace('\\', '/'),
                sha256(content),
                displayName(file.getOriginalFilename()),
                content.length);
    }

    /** Deletes a stored file, tolerating one that has already gone. */
    public void delete(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return;
        }
        Path root = Path.of(properties.getDirectory()).toAbsolutePath().normalize();
        Path target = root.resolve(storagePath).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete the stored file", e);
        }
    }

    private void requireAllowedContentType(String contentType) {
        String declared = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        // An allowlist, never a denylist: an unknown type is refused rather
        // than waved through because nobody thought to ban it.
        boolean allowed =
                properties.getAllowedContentTypes().stream()
                        .map(type -> type.toLowerCase(Locale.ROOT))
                        .anyMatch(declared::equals);
        if (!allowed) {
            throw new UnsupportedFormatException(
                    "Upload a PDF, a Word document or a plain-text file");
        }
    }

    /** The uploaded name, stripped of any path component and truncated. */
    private String displayName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "upload";
        }
        String base = Path.of(originalFilename).getFileName().toString();
        return base.length() > 300 ? base.substring(0, 300) : base;
    }

    /** A conservative extension for the stored copy; anything odd becomes {@code .bin}. */
    private String extensionOf(String originalFilename) {
        String name = displayName(originalFilename);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return ".bin";
        }
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return extension.matches("[a-z0-9]{1,8}") ? "." + extension : ".bin";
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the platform", e);
        }
    }
}
