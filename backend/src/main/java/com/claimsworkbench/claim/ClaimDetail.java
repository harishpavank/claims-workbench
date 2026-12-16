package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ClaimDetail(
        Long id,
        String claimNumber,
        ClaimStatus status,
        long version,
        List<ClaimStatus> allowedTransitions,
        String adjusterName,
        LocalDate incidentDate,
        Instant reportedAt,
        String description,
        String currency,
        BigDecimal estimatedTotalCost,
        BigDecimal paidAmount,
        BigDecimal outstandingExposure,
        Instant dueAt,
        boolean overdue,
        Instant updatedAt,
        PolicyView policy,
        ClaimantView claimant) {

    public record PolicyView(
            Long id,
            String policyNumber,
            LineOfBusiness lineOfBusiness,
            String market,
            String currency,
            BigDecimal coverLimit,
            LocalDate startDate,
            LocalDate endDate) {
    }

    public record ClaimantView(Long id, String fullName, String email, String phone) {
    }

    static ClaimDetail from(Claim claim, Instant now) {
        Policy p = claim.getPolicy();
        Claimant c = claim.getClaimant();
        return new ClaimDetail(
                claim.getId(),
                claim.getClaimNumber(),
                claim.getStatus(),
                claim.getVersion(),
                claim.getStatus().allowedNext(),
                claim.getAdjusterName(),
                claim.getIncidentDate(),
                claim.getReportedAt(),
                claim.getDescription(),
                p.getCurrency(),
                claim.getEstimatedTotalCost(),
                claim.getPaidAmount(),
                claim.outstandingExposure(),
                claim.getDueAt(),
                claim.isOverdue(now),
                claim.getUpdatedAt(),
                new PolicyView(p.getId(), p.getPolicyNumber(), p.getLineOfBusiness(), p.getMarket(),
                        p.getCurrency(), p.getCoverLimit(), p.getStartDate(), p.getEndDate()),
                new ClaimantView(c.getId(), c.getFullName(), c.getEmail(), c.getPhone()));
    }
}
