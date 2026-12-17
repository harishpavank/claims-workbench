package com.claimsworkbench.document;

/** Maps to 413 FILE_TOO_LARGE. */
public class FileTooLargeException extends RuntimeException {

    public FileTooLargeException(long maxBytes) {
        super("The file is larger than the " + (maxBytes / (1024 * 1024)) + " MB limit.");
    }
}
