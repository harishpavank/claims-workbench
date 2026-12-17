package com.claimsworkbench.claim;

/** The claim is REJECTED or SETTLED and must be reopened before this change. Maps to 422 CLAIM_CLOSED. */
public class ClaimClosedException extends RuntimeException {

    public ClaimClosedException(ClaimStatus status) {
        super("The claim is " + status + ". Reopen it before changing the estimate.");
    }
}
