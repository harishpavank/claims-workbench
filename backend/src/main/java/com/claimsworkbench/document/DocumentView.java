package com.claimsworkbench.document;

import java.time.Instant;

/** A document as the API shows it. The storage key stays on the server. */
public record DocumentView(
        Long id,
        Long claimId,
        String fileName,
        String contentType,
        long sizeBytes,
        String uploadedBy,
        Instant uploadedAt) {

    static DocumentView from(Document document) {
        return new DocumentView(document.getId(), document.getClaimId(), document.getFileName(),
                document.getContentType(), document.getSizeBytes(), document.getUploadedBy(),
                document.getUploadedAt());
    }
}
