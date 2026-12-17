package com.claimsworkbench.document;

/** Maps to 415 UNSUPPORTED_FILE_TYPE. */
public class UnsupportedFileTypeException extends RuntimeException {

    public UnsupportedFileTypeException() {
        super("Only PDF, JPG and PNG files are accepted. The file's content is not one of these.");
    }
}
