package com.claimsworkbench.common;

/** A field is missing or invalid for the requested change. Maps to 400 VALIDATION_FAILED. */
public class ValidationFailedException extends RuntimeException {

    public ValidationFailedException(String message) {
        super(message);
    }
}
