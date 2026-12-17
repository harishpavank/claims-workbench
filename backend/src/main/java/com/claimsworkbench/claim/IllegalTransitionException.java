package com.claimsworkbench.claim;

/** The status rules do not allow this move. Maps to 422 ILLEGAL_TRANSITION. */
public class IllegalTransitionException extends RuntimeException {

    public IllegalTransitionException(ClaimStatus from, ClaimStatus to) {
        super("A claim cannot move from " + from + " to " + to + ". Allowed next: " + from.allowedNext() + ".");
    }
}
