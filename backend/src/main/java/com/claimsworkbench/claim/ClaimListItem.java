package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.time.Instant;

public record ClaimListItem(
        Long id,
        String claimNumber,
        ClaimStatus status,
        String market,
        LineOfBusiness lineOfBusiness,
        String policyNumber,
        String claimantName,
        String adjusterName,
        String currency,
        BigDecimal estimatedTotalCost,
        BigDecimal paidAmount,
        BigDecimal outstandingExposure,
        Instant dueAt,
        boolean overdue,
        Instant updatedAt) {

    static ClaimListItem from(Claim claim, Instant now) {
        Policy policy = claim.getPolicy();
        return new ClaimListItem(
                claim.getId(),
                claim.getClaimNumber(),
                claim.getStatus(),
                policy.getMarket(),
                policy.getLineOfBusiness(),
                policy.getPolicyNumber(),
                claim.getClaimant().getFullName(),
                claim.getAdjusterName(),
                policy.getCurrency(),
                claim.getEstimatedTotalCost(),
                claim.getPaidAmount(),
                claim.outstandingExposure(),
                claim.getDueAt(),
                claim.isOverdue(now),
                claim.getUpdatedAt());
    }
}
