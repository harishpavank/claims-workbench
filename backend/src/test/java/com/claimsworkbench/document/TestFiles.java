package com.claimsworkbench.document;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.springframework.mock.web.MockMultipartFile;

/** Small files with real PDF, PNG and JPEG signatures for tests. */
public final class TestFiles {

    public static final byte[] PNG_HEADER = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13};
    public static final byte[] JPEG_HEADER = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F'};

    private TestFiles() {
    }

    public static byte[] pdfBytes(int size) {
        byte[] content = Arrays.copyOf("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII), size);
        return content;
    }

    public static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", pdfBytes(64));
    }
}
