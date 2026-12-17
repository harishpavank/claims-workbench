package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.claimsworkbench.common.ValidationFailedException;

@Entity
@Table(name = "claim")
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String claimNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claimant_id", nullable = false)
    private Claimant claimant;

    @Column(nullable = false)
    private String adjusterName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimStatus status;

    @Column(nullable = false)
    private LocalDate incidentDate;

    @Column(nullable = false)
    private Instant reportedAt;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal estimatedTotalCost;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal paidAmount;

    @Column(nullable = false)
    private Instant dueAt;

    @Column(nullable = false)
    private Instant updatedAt;

    /** Time of the latest rejection; kept after reopening and replaced if the claim is rejected again. */
    private Instant rejectedAt;

    @Version
    @Column(nullable = false)
    private long version;

    /** A reopened claim is due this long after reopening, so it is not overdue at once. To confirm with the business. */
    static final Duration REOPEN_DUE_IN = Duration.ofDays(5);

    protected Claim() {
    }

    Claim(String claimNumber, Policy policy, Claimant claimant, String adjusterName, ClaimStatus status,
          LocalDate incidentDate, Instant reportedAt, String description,
          BigDecimal estimatedTotalCost, BigDecimal paidAmount, Instant dueAt, Instant updatedAt,
          Instant rejectedAt) {
        this.claimNumber = claimNumber;
        this.policy = policy;
        this.claimant = claimant;
        this.adjusterName = adjusterName;
        this.status = status;
        this.incidentDate = incidentDate;
        this.reportedAt = reportedAt;
        this.description = description;
        this.estimatedTotalCost = estimatedTotalCost;
        this.paidAmount = paidAmount;
        this.dueAt = dueAt;
        this.updatedAt = updatedAt;
        this.rejectedAt = rejectedAt;
    }

    /**
     * Applies a status change under the rules in DESIGN.md section 4 and returns the timeline event to save
     * with it. The claim is left unchanged if any rule fails.
     *
     * @param latestDocumentAt when the claim's newest document was uploaded, or null if it has none
     * @throws IllegalTransitionException if the move is not allowed from the current status
     * @throws ValidationFailedException  if a field the move needs is missing or invalid
     * @throws EvidenceRequiredException  if a rejected claim is reopened with no document since the rejection
     */
    public ClaimEvent changeStatus(StatusChange change, String actor, Instant now, Instant latestDocumentAt) {
        ClaimStatus from = status;
        ClaimStatus to = change.toStatus();
        if (to == null) {
            throw new ValidationFailedException("toStatus is required.");
        }
        if (!from.allowedNext().contains(to)) {
            throw new IllegalTransitionException(from, to);
        }

        String reason = trimToNull(change.reason());
        String authorisedBy = trimToNull(change.authorisedBy());
        BigDecimal newPaidAmount = change.paidAmount();
        BigDecimal newEstimate = change.estimatedTotalCost();
        boolean settling = to == ClaimStatus.SETTLED;
        boolean reopening = from.isClosed() && to == ClaimStatus.IN_REVIEW;
        boolean reopeningSettled = reopening && from == ClaimStatus.SETTLED;

        List<String> problems = new ArrayList<>();
        if (reasonRequired(from, to) && reason == null) {
            problems.add("reason is required to move from " + from + " to " + to + ".");
        }

        if (settling) {
            if (newPaidAmount == null) {
                problems.add("paidAmount is required to settle a claim.");
            } else {
                if (newPaidAmount.compareTo(paidAmount) < 0) {
                    problems.add("paidAmount is the total paid to date and cannot be lower than "
                            + money(paidAmount) + ".");
                }
                if (newPaidAmount.compareTo(policy.getCoverLimit()) > 0) {
                    problems.add("paidAmount cannot be higher than the cover limit of "
                            + money(policy.getCoverLimit()) + ".");
                }
            }
        } else if (newPaidAmount != null) {
            problems.add("paidAmount is only accepted when settling a claim.");
        }

        if (reopeningSettled) {
            if (authorisedBy == null) {
                problems.add("authorisedBy is required to reopen a settled claim.");
            }
            if (newEstimate == null) {
                problems.add("estimatedTotalCost is required to reopen a settled claim.");
            } else if (newEstimate.compareTo(paidAmount) < 0) {
                problems.add("estimatedTotalCost cannot be lower than the amount already paid, "
                        + money(paidAmount) + ".");
            }
        } else if (newEstimate != null) {
            problems.add("estimatedTotalCost is only accepted when reopening a settled claim.");
        }

        if (!reopening && authorisedBy != null) {
            problems.add("authorisedBy is only accepted when reopening a claim.");
        }

        if (!problems.isEmpty()) {
            throw new ValidationFailedException(String.join(" ", problems));
        }

        if (reopening && from == ClaimStatus.REJECTED && !hasDocumentSinceRejection(latestDocumentAt)) {
            throw new EvidenceRequiredException();
        }

        status = to;
        if (to == ClaimStatus.REJECTED) {
            rejectedAt = now;
        }
        updatedAt = now;
        if (settling) {
            paidAmount = newPaidAmount;
        }
        if (reopeningSettled) {
            estimatedTotalCost = newEstimate;
        }
        if (reopening) {
            // paidAmount is kept: that money has already been paid.
            dueAt = now.plus(REOPEN_DUE_IN);
            return new ClaimEvent(id, ClaimEventType.CLAIM_REOPENED, actor,
                    reopenDetail(from, reason, authorisedBy, reopeningSettled ? newEstimate : null), now);
        }

        StringBuilder detail = new StringBuilder("From " + from + " to " + to);
        if (reason != null) {
            detail.append("; reason: ").append(reason);
        }
        if (settling) {
            detail.append("; paid to date: ").append(money(newPaidAmount));
        }
        return new ClaimEvent(id, ClaimEventType.STATUS_CHANGED, actor, detail.toString(), now);
    }

    /**
     * Sets a new estimated total cost and returns the timeline event to save with it.
     *
     * @throws ClaimClosedException      if the claim is REJECTED or SETTLED; it must be reopened first
     * @throws ValidationFailedException if the estimate is missing or below the amount already paid
     */
    public ClaimEvent updateEstimate(BigDecimal newEstimate, String actor, Instant now) {
        if (status.isClosed()) {
            throw new ClaimClosedException(status);
        }
        if (newEstimate == null) {
            throw new ValidationFailedException("estimatedTotalCost is required.");
        }
        if (newEstimate.compareTo(paidAmount) < 0) {
            throw new ValidationFailedException("estimatedTotalCost cannot be lower than the amount already paid, "
                    + money(paidAmount) + ".");
        }
        BigDecimal previous = estimatedTotalCost;
        estimatedTotalCost = newEstimate;
        updatedAt = now;
        return new ClaimEvent(id, ClaimEventType.ESTIMATE_UPDATED, actor,
                "Estimate changed from " + money(previous) + " to " + money(newEstimate), now);
    }

    private boolean hasDocumentSinceRejection(Instant latestDocumentAt) {
        // With no recorded rejection time, any document counts.
        return latestDocumentAt != null && (rejectedAt == null || latestDocumentAt.isAfter(rejectedAt));
    }

    static boolean reasonRequired(ClaimStatus from, ClaimStatus to) {
        return switch (to) {
            case AWAITING_INFO, REJECTED -> true;
            case IN_REVIEW -> from == ClaimStatus.APPROVED || from.isClosed();
            default -> false;
        };
    }

    private String reopenDetail(ClaimStatus from, String reason, String authorisedBy, BigDecimal newEstimate) {
        StringBuilder detail = new StringBuilder("Reopened from " + from + "; reason: " + reason);
        if (authorisedBy != null) {
            detail.append("; authorised by: ").append(authorisedBy);
        }
        if (newEstimate != null) {
            detail.append("; new estimate: ").append(money(newEstimate));
        }
        return detail.toString();
    }

    private String money(BigDecimal amount) {
        return amount.toPlainString() + " " + policy.getCurrency();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** estimatedTotalCost - paidAmount, never below zero, and zero once the claim is closed. */
    public BigDecimal outstandingExposure() {
        if (status.isClosed()) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal remaining = estimatedTotalCost.subtract(paidAmount);
        return remaining.signum() < 0 ? BigDecimal.ZERO.setScale(2) : remaining;
    }

    public boolean isOverdue(Instant now) {
        return !status.isClosed() && dueAt.isBefore(now);
    }

    public Long getId() { return id; }
    public String getClaimNumber() { return claimNumber; }
    public Policy getPolicy() { return policy; }
    public Claimant getClaimant() { return claimant; }
    public String getAdjusterName() { return adjusterName; }
    public ClaimStatus getStatus() { return status; }
    public LocalDate getIncidentDate() { return incidentDate; }
    public Instant getReportedAt() { return reportedAt; }
    public String getDescription() { return description; }
    public BigDecimal getEstimatedTotalCost() { return estimatedTotalCost; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public Instant getDueAt() { return dueAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getRejectedAt() { return rejectedAt; }
    public long getVersion() { return version; }
}
