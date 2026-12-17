package com.claimsworkbench.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Files on local disk. Each file is stored under a generated key, never the uploader's file name,
 * so a name such as ../../x.pdf cannot choose where the file is written.
 */
@Component
public class DocumentStorage {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorage.class);

    private final Path root;

    public DocumentStorage(@Value("${app.documents.storage-dir}") Path root) {
        this.root = root.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create document storage at " + this.root, e);
        }
    }

    /** Writes the content to a new file and returns its storage key. */
    public String store(InputStream content) {
        String key = UUID.randomUUID().toString();
        try {
            Files.copy(content, resolve(key)); // fails rather than overwrite an existing file
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store document", e);
        }
        return key;
    }

    public Path resolve(String storageKey) {
        Path path = root.resolve(storageKey).normalize();
        if (!root.equals(path.getParent())) {
            throw new IllegalArgumentException("Storage key points outside document storage: " + storageKey);
        }
        return path;
    }

    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException e) {
            log.warn("Could not delete unused document file {}", storageKey, e);
        }
    }

    public Path root() {
        return root;
    }
}
