package com.claimsworkbench.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.claimsworkbench.claim.Claim;
import com.claimsworkbench.claim.ClaimEvent;
import com.claimsworkbench.claim.ClaimEventRepository;
import com.claimsworkbench.claim.ClaimEventType;
import com.claimsworkbench.claim.ClaimRepository;
import com.claimsworkbench.common.NotFoundException;
import com.claimsworkbench.common.ValidationFailedException;

@Service
public class DocumentService {

    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    static final int MAX_FILE_NAME_LENGTH = 255;

    private final DocumentRepository documents;
    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final DocumentStorage storage;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public DocumentService(DocumentRepository documents, ClaimRepository claims, ClaimEventRepository events,
                           DocumentStorage storage, PlatformTransactionManager txManager, Clock clock) {
        this.documents = documents;
        this.claims = claims;
        this.events = events;
        this.storage = storage;
        this.transaction = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    /**
     * Stores the file first, then the row and its DOCUMENT_ADDED event in one transaction. If that transaction
     * fails the file is deleted, so the worst case is an unused file, never a row pointing at nothing
     * (DESIGN.md section 6). Uploads are allowed in every status, including REJECTED, because evidence is
     * needed to reopen a rejected claim.
     */
    public DocumentView upload(Long claimId, MultipartFile file) {
        Claim claim = claims.findById(claimId)
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " was not found."));
        if (file == null || file.isEmpty()) {
            throw new ValidationFailedException("file is required and cannot be empty.");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new FileTooLargeException(MAX_SIZE_BYTES);
        }
        DocumentType type = DocumentType.detect(readHeader(file)).orElseThrow(UnsupportedFileTypeException::new);

        String storageKey;
        try (InputStream content = file.getInputStream()) {
            storageKey = storage.store(content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }

        String fileName = cleanFileName(file.getOriginalFilename());
        try {
            return transaction.execute(status -> {
                Document saved = documents.save(new Document(claimId, fileName, type.mediaType(), file.getSize(),
                        storageKey, claim.getAdjusterName(), clock.instant()));
                events.save(new ClaimEvent(claimId, ClaimEventType.DOCUMENT_ADDED, saved.getUploadedBy(),
                        "File: " + fileName, saved.getUploadedAt()));
                return DocumentView.from(saved);
            });
        } catch (RuntimeException e) {
            storage.delete(storageKey);
            throw e;
        }
    }

    public List<DocumentView> list(Long claimId) {
        if (!claims.existsById(claimId)) {
            throw new NotFoundException("Claim " + claimId + " was not found.");
        }
        return documents.findByClaimIdOrderByUploadedAtDescIdDesc(claimId).stream()
                .map(DocumentView::from)
                .toList();
    }

    public StoredDocument open(Long documentId) {
        Document document = documents.findById(documentId)
                .orElseThrow(() -> new NotFoundException("Document " + documentId + " was not found."));
        Path path = storage.resolve(document.getStorageKey());
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("The file for document " + documentId + " is missing.");
        }
        return new StoredDocument(DocumentView.from(document), path);
    }

    public record StoredDocument(DocumentView document, Path path) {
    }

    /**
     * The name shown to users: the last part of the uploaded name, without folders or control characters.
     * It is only ever displayed and used in the download header, never as a path.
     */
    static String cleanFileName(String original) {
        if (original == null) {
            return "document";
        }
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        name = name.replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            return "document";
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(0, MAX_FILE_NAME_LENGTH) : name;
    }

    private static byte[] readHeader(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(DocumentType.HEADER_LENGTH);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
    }
}
