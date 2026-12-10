package com.marketplace.profile.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.stream.Stream;

@Component
public class UserAvatarStorage {

    private static final String PUBLIC_URL_PREFIX = "/uploads/user_avatar/";
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "png");

    private final Path avatarDirectory;

    public UserAvatarStorage(
            @Value("${app.upload.user-avatar-dir:uploads/user_avatar}") String avatarDirectory
    ) {
        this.avatarDirectory = Paths.get(avatarDirectory).toAbsolutePath().normalize();
    }

    public String store(long userId, MultipartFile image, String extension) {
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Unsupported avatar extension");
        }

        Path temporaryFile = null;
        try {
            Files.createDirectories(avatarDirectory);
            String filename = userId + "." + extension;
            Path destination = avatarDirectory.resolve(filename).normalize();
            if (!destination.getParent().equals(avatarDirectory)) {
                throw new IllegalArgumentException("Invalid avatar filename");
            }

            temporaryFile = Files.createTempFile(avatarDirectory, userId + "-", ".tmp");
            try (InputStream input = image.getInputStream()) {
                Files.copy(input, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
            }

            try {
                Files.move(
                        temporaryFile,
                        destination,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, destination, StandardCopyOption.REPLACE_EXISTING);
            }
            return PUBLIC_URL_PREFIX + filename;
        } catch (IOException exception) {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw new UncheckedIOException(exception);
        }
    }

    public void deleteOtherVersions(long userId, String activeAvatarUrl) {
        String activeFilename = filenameForUser(userId, activeAvatarUrl);
        deleteFiles(userId, activeFilename);
    }

    public void deleteAllVersions(long userId) {
        deleteFiles(userId, null);
    }

    public void deleteVersion(long userId, String avatarUrl) {
        String filename = filenameForUser(userId, avatarUrl);
        deleteFile(avatarDirectory.resolve(filename));
    }

    private String filenameForUser(long userId, String avatarUrl) {
        for (String extension : ALLOWED_EXTENSIONS) {
            String filename = userId + "." + extension;
            if ((PUBLIC_URL_PREFIX + filename).equals(avatarUrl)) {
                return filename;
            }
        }
        throw new IllegalArgumentException("Avatar URL does not belong to the user");
    }

    private void deleteFiles(long userId, String keepFilename) {
        if (!Files.isDirectory(avatarDirectory)) {
            return;
        }

        String prefix = userId + ".";
        try (Stream<Path> files = Files.list(avatarDirectory)) {
            for (Path file : files
                    .filter(candidate -> candidate.getFileName().toString().startsWith(prefix))
                    .filter(candidate -> !candidate.getFileName().toString().equals(keepFilename))
                    .toList()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void deleteFile(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
