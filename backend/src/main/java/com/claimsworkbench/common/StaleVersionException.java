package com.claimsworkbench.common;

/** The client's version is not the stored version. Maps to 409 STALE_VERSION. */
public class StaleVersionException extends RuntimeException {

    public StaleVersionException(long expected, long actual) {
        super("Client sent version " + expected + " but the stored version is " + actual + ".");
    }
}
