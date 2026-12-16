package com.claimsworkbench.claim;

import java.util.List;

/**
 * Claim statuses and the moves the status rules allow (DESIGN.md section 4).
 * The extra rules on each move (reason, paid amount, evidence, approver) are checked when the move is made.
 */
public enum ClaimStatus {
    NEW,
    IN_REVIEW,
    AWAITING_INFO,
    APPROVED,
    REJECTED,
    SETTLED;

    public static final List<ClaimStatus> CLOSED = List.of(REJECTED, SETTLED);

    public List<ClaimStatus> allowedNext() {
        return switch (this) {
            case NEW -> List.of(IN_REVIEW);
            case IN_REVIEW -> List.of(AWAITING_INFO, APPROVED, REJECTED);
            case AWAITING_INFO -> List.of(IN_REVIEW, REJECTED);
            case APPROVED -> List.of(SETTLED, IN_REVIEW);
            case REJECTED, SETTLED -> List.of(IN_REVIEW);
        };
    }

    public boolean isClosed() {
        return CLOSED.contains(this);
    }
}
