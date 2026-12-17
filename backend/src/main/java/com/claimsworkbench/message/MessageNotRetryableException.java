package com.claimsworkbench.message;

/** Only a FAILED message can be queued again. Maps to 422 ILLEGAL_TRANSITION. */
public class MessageNotRetryableException extends RuntimeException {

    public MessageNotRetryableException(Long id) {
        super("Message " + id + " has already been sent. Only a FAILED message can be retried.");
    }
}
