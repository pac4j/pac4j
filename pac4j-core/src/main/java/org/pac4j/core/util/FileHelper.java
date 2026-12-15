package org.pac4j.core.util;

import lombok.extern.slf4j.Slf4j;
import lombok.val;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

/**
 * Helper for files.
 *
 * @author Jerome LELEU
 * @since 6.5.0
 */
@Slf4j
public class FileHelper {

    /**
     * Save a text content (in UTF-8) into a file that only its owner can read and write.
     *
     * @param target the file to create or overwrite
     * @param content the content to save
     * @throws IOException if the file cannot be protected or written
     */
    public static void savePrivateFile(final Path target, final String content) throws IOException {
        savePrivateFile(target, content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Save a binary content into a file that only its owner can read and write.
     *
     * @param target the file to create or overwrite
     * @param content the content to save
     * @throws IOException if the file cannot be protected or written
     */
    public static void savePrivateFile(final Path target, final byte[] content) throws IOException {
        try {
            val permissions = PosixFilePermissions.fromString("rw-------");
            // the permissions are restricted before the private content is written
            if (Files.exists(target)) {
                Files.setPosixFilePermissions(target, permissions);
            } else {
                Files.createFile(target, PosixFilePermissions.asFileAttribute(permissions));
            }
        } catch (final UnsupportedOperationException e) {
            LOGGER.warn("POSIX file permissions are not supported for path: {}", target);
        }
        Files.write(target, content);
    }
}
