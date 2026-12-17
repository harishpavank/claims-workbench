package com.claimsworkbench.document;

import java.util.Arrays;
import java.util.Optional;

/** The accepted file types, recognised by their first bytes rather than the file name or declared type. */
public enum DocumentType {
    PDF("application/pdf", new byte[] {'%', 'P', 'D', 'F', '-'}),
    PNG("image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}),
    JPEG("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

    /** Enough leading bytes to recognise every type. */
    public static final int HEADER_LENGTH = 8;

    private final String mediaType;
    private final byte[] signature;

    DocumentType(String mediaType, byte[] signature) {
        this.mediaType = mediaType;
        this.signature = signature;
    }

    public String mediaType() {
        return mediaType;
    }

    public static Optional<DocumentType> detect(byte[] header) {
        return Arrays.stream(values())
                .filter(type -> header.length >= type.signature.length
                        && Arrays.equals(header, 0, type.signature.length, type.signature, 0, type.signature.length))
                .findFirst();
    }
}
