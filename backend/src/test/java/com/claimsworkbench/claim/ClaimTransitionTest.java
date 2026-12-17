package com.claimsworkbench.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.claimsworkbench.common.ValidationFailedException;

class ClaimTransitionTest {

    static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    static final Instant OLD_DUE = NOW.minus(Duration.ofDays(3));
    static final BigDecimal ESTIMATE = new BigDecimal("8900.00");
    static final BigDecimal PAID = new BigDecimal("2500.00");
    static final BigDecimal COVER_LIMIT = new BigDecimal("50000.00");
    /** A rejected fixture claim was rejected a day ago. */
    static final Instant REJECTED_AT = NOW.minus(Duration.ofDays(1));
    /** A document uploaded after that rejection. */
    static final Instant EVIDENCE = NOW.minus(Duration.ofMinutes(1));

    /** The status rules table in DESIGN.md section 4, written out independently of ClaimStatus. */
    static final Set<String> ALLOWED = Set.of(
            "NEW>IN_REVIEW",
            "IN_REVIEW>AWAITING_INFO", "IN_REVIEW>APPROVED", "IN_REVIEW>REJECTED",
            "AWAITING_INFO>IN_REVIEW", "AWAITING_INFO>REJECTED",
            "APPROVED>SETTLED", "APPROVED>IN_REVIEW",
            "REJECTED>IN_REVIEW",
            "SETTLED>IN_REVIEW");

    static Claim claim(ClaimStatus status) {
        Policy policy = new Policy("GB-MOT-1", LineOfBusiness.MOTOR, "GB", "GBP", COVER_LIMIT,
                LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"));
        Claimant claimant = new Claimant("Test Claimant", null, null);
        return new Claim("CLM-1", policy, claimant, "Jordan Lee", status, LocalDate.parse("2026-12-01"),
                NOW.minus(Duration.ofDays(10)), "Test claim", ESTIMATE, PAID, OLD_DUE, NOW.minus(Duration.ofDays(1)),
                status == ClaimStatus.REJECTED ? REJECTED_AT : null);
    }

    /** A request that meets every extra rule for the move. */
    static StatusChange validChange(ClaimStatus from, ClaimStatus to) {
        String reason = Claim.reasonRequired(from, to) ? "A reason" : null;
        BigDecimal paid = to == ClaimStatus.SETTLED ? ESTIMATE : null;
        boolean reopenSettled = from == ClaimStatus.SETTLED && to == ClaimStatus.IN_REVIEW;
        return new StatusChange(to, reason, paid,
                reopenSettled ? "Claims Manager" : null,
                reopenSettled ? new BigDecimal("12000.00") : null);
    }

    static Stream<Arguments> allPairs() {
        return Stream.of(ClaimStatus.values()).flatMap(from -> Stream.of(ClaimStatus.values())
                .map(to -> Arguments.of(from, to, ALLOWED.contains(from + ">" + to))));
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allPairs")
    void everyPairIsAllowedOrBlockedAsDesigned(ClaimStatus from, ClaimStatus to, boolean allowed) {
        Claim claim = claim(from);

        if (allowed) {
            ClaimEvent event = claim.changeStatus(validChange(from, to), "Jordan Lee", NOW, EVIDENCE);
            assertThat(claim.getStatus()).isEqualTo(to);
            assertThat(claim.getUpdatedAt()).isEqualTo(NOW);
            assertThat(event.getType()).isEqualTo(from.isClosed()
                    ? ClaimEventType.CLAIM_REOPENED : ClaimEventType.STATUS_CHANGED);
            assertThat(event.getActor()).isEqualTo("Jordan Lee");
            assertThat(event.getOccurredAt()).isEqualTo(NOW);
        } else {
            assertThatThrownBy(() -> claim.changeStatus(validChange(from, to), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(IllegalTransitionException.class);
            assertThat(claim.getStatus()).isEqualTo(from);
        }
    }

    @Test
    void allowedTransitionsMatchTheRulesTable() {
        for (ClaimStatus from : ClaimStatus.values()) {
            for (ClaimStatus to : from.allowedNext()) {
                assertThat(ALLOWED).contains(from + ">" + to);
            }
        }
        long listed = Stream.of(ClaimStatus.values()).mapToLong(s -> s.allowedNext().size()).sum();
        assertThat(listed).isEqualTo(ALLOWED.size());
    }

    @Test
    void missingTargetStatusIsInvalid() {
        assertThatThrownBy(() -> claim(ClaimStatus.NEW).changeStatus(
                new StatusChange(null, null, null, null, null), "Jordan Lee", NOW, EVIDENCE))
                .isInstanceOf(ValidationFailedException.class);
    }

    @Nested
    class Reasons {

        static Stream<Arguments> movesNeedingReason() {
            return Stream.of(
                    Arguments.of(ClaimStatus.IN_REVIEW, ClaimStatus.AWAITING_INFO),
                    Arguments.of(ClaimStatus.IN_REVIEW, ClaimStatus.REJECTED),
                    Arguments.of(ClaimStatus.AWAITING_INFO, ClaimStatus.REJECTED),
                    Arguments.of(ClaimStatus.APPROVED, ClaimStatus.IN_REVIEW),
                    Arguments.of(ClaimStatus.REJECTED, ClaimStatus.IN_REVIEW),
                    Arguments.of(ClaimStatus.SETTLED, ClaimStatus.IN_REVIEW));
        }

        @ParameterizedTest(name = "{0} -> {1} needs a reason")
        @MethodSource("movesNeedingReason")
        void blockedWithoutReason(ClaimStatus from, ClaimStatus to) {
            StatusChange valid = validChange(from, to);
            for (String missing : new String[] {null, "", "   "}) {
                Claim claim = claim(from);
                StatusChange change = new StatusChange(to, missing, valid.paidAmount(), valid.authorisedBy(),
                        valid.estimatedTotalCost());
                assertThatThrownBy(() -> claim.changeStatus(change, "Jordan Lee", NOW, EVIDENCE))
                        .isInstanceOf(ValidationFailedException.class)
                        .hasMessageContaining("reason is required");
                assertThat(claim.getStatus()).isEqualTo(from);
            }
        }

        @Test
        void reasonIsRecordedInTheEvent() {
            ClaimEvent event = claim(ClaimStatus.IN_REVIEW).changeStatus(
                    new StatusChange(ClaimStatus.REJECTED, "  Damage predates the policy  ", null, null, null),
                    "Jordan Lee", NOW, EVIDENCE);
            assertThat(event.getDetail()).isEqualTo("From IN_REVIEW to REJECTED; reason: Damage predates the policy");
        }
    }

    @Nested
    class Settling {

        ClaimEvent settle(Claim claim, String paid) {
            return claim.changeStatus(new StatusChange(ClaimStatus.SETTLED, null,
                    paid == null ? null : new BigDecimal(paid), null, null), "Jordan Lee", NOW, EVIDENCE);
        }

        @Test
        void recordsTotalPaidToDate() {
            Claim claim = claim(ClaimStatus.APPROVED);
            ClaimEvent event = settle(claim, "8900.00");
            assertThat(claim.getPaidAmount()).isEqualByComparingTo("8900.00");
            assertThat(claim.outstandingExposure()).isEqualByComparingTo("0");
            assertThat(event.getDetail()).contains("paid to date: 8900.00 GBP");
        }

        @Test
        void allowsPaidEqualToPreviousAndToCoverLimit() {
            Claim samePaid = claim(ClaimStatus.APPROVED);
            settle(samePaid, "2500.00");
            assertThat(samePaid.getStatus()).isEqualTo(ClaimStatus.SETTLED);

            Claim atLimit = claim(ClaimStatus.APPROVED);
            settle(atLimit, "50000.00");
            assertThat(atLimit.getPaidAmount()).isEqualByComparingTo(COVER_LIMIT);
        }

        @Test
        void blockedWithoutPaidAmount() {
            Claim claim = claim(ClaimStatus.APPROVED);
            assertThatThrownBy(() -> settle(claim, null))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("paidAmount is required");
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.APPROVED);
        }

        @Test
        void blockedWhenPaidAmountGoesDown() {
            Claim claim = claim(ClaimStatus.APPROVED);
            assertThatThrownBy(() -> settle(claim, "2499.99"))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("cannot be lower than 2500.00 GBP");
            assertThat(claim.getPaidAmount()).isEqualByComparingTo(PAID);
        }

        @Test
        void blockedAboveCoverLimit() {
            Claim claim = claim(ClaimStatus.APPROVED);
            assertThatThrownBy(() -> settle(claim, "50000.01"))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("cover limit");
        }

        @Test
        void paidAmountRejectedOnOtherMoves() {
            Claim claim = claim(ClaimStatus.IN_REVIEW);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.APPROVED, null,
                    new BigDecimal("100.00"), null, null), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("only accepted when settling");
        }
    }

    @Nested
    class Reopening {

        @Test
        void reopenRejectedKeepsPaidResetsDueAndRecordsEvent() {
            Claim claim = claim(ClaimStatus.REJECTED);
            ClaimEvent event = claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Appeal upheld",
                    null, null, null), "Jordan Lee", NOW, EVIDENCE);

            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.IN_REVIEW);
            assertThat(claim.getPaidAmount()).isEqualByComparingTo(PAID);
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo(ESTIMATE);
            assertThat(claim.getDueAt()).isEqualTo(NOW.plus(Duration.ofDays(5)));
            assertThat(claim.isOverdue(NOW)).isFalse();
            assertThat(event.getType()).isEqualTo(ClaimEventType.CLAIM_REOPENED);
            assertThat(event.getDetail()).isEqualTo("Reopened from REJECTED; reason: Appeal upheld");
        }

        @Test
        void reopenRejectedRecordsApproverWhenGiven() {
            ClaimEvent event = claim(ClaimStatus.REJECTED).changeStatus(new StatusChange(ClaimStatus.IN_REVIEW,
                    "Appeal upheld", null, "Claims Manager", null), "Jordan Lee", NOW, EVIDENCE);
            assertThat(event.getDetail()).contains("authorised by: Claims Manager");
        }

        @Test
        void reopenSettledSetsNewEstimateAndKeepsPaid() {
            Claim claim = claim(ClaimStatus.SETTLED);
            ClaimEvent event = claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW,
                    "Hidden chassis damage", null, "Claims Manager", new BigDecimal("12000.00")), "Jordan Lee", NOW, EVIDENCE);

            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.IN_REVIEW);
            assertThat(claim.getPaidAmount()).isEqualByComparingTo(PAID);
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo("12000.00");
            assertThat(claim.outstandingExposure()).isEqualByComparingTo("9500.00");
            assertThat(claim.getDueAt()).isEqualTo(NOW.plus(Duration.ofDays(5)));
            assertThat(event.getType()).isEqualTo(ClaimEventType.CLAIM_REOPENED);
            assertThat(event.getDetail()).isEqualTo("Reopened from SETTLED; reason: Hidden chassis damage; "
                    + "authorised by: Claims Manager; new estimate: 12000.00 GBP");
        }

        @Test
        void reopenSettledAllowsEstimateEqualToPaid() {
            Claim claim = claim(ClaimStatus.SETTLED);
            claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck", null, "Claims Manager",
                    new BigDecimal("2500.00")), "Jordan Lee", NOW, EVIDENCE);
            assertThat(claim.outstandingExposure()).isEqualByComparingTo("0");
        }

        @Test
        void reopenSettledNeedsApprover() {
            Claim claim = claim(ClaimStatus.SETTLED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck",
                    null, " ", new BigDecimal("12000.00")), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("authorisedBy is required");
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.SETTLED);
            assertThat(claim.getDueAt()).isEqualTo(OLD_DUE);
        }

        @Test
        void reopenSettledNeedsNewEstimate() {
            Claim claim = claim(ClaimStatus.SETTLED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck",
                    null, "Claims Manager", null), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("estimatedTotalCost is required");
        }

        @Test
        void reopenSettledEstimateCannotBeBelowPaid() {
            Claim claim = claim(ClaimStatus.SETTLED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck",
                    null, "Claims Manager", new BigDecimal("2499.99")), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("cannot be lower than the amount already paid");
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo(ESTIMATE);
        }

        @Test
        void newEstimateOnlyAcceptedWhenReopeningSettled() {
            Claim claim = claim(ClaimStatus.REJECTED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Appeal",
                    null, null, new BigDecimal("12000.00")), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("only accepted when reopening a settled claim");
        }

        @Test
        void approverOnlyAcceptedWhenReopening() {
            Claim claim = claim(ClaimStatus.APPROVED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck",
                    null, "Claims Manager", null), "Jordan Lee", NOW, EVIDENCE))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("authorisedBy is only accepted when reopening");
        }

        @Test
        void approvedBackToReviewIsNotAReopening() {
            Claim claim = claim(ClaimStatus.APPROVED);
            ClaimEvent event = claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Recheck",
                    null, null, null), "Jordan Lee", NOW, EVIDENCE);
            assertThat(event.getType()).isEqualTo(ClaimEventType.STATUS_CHANGED);
            assertThat(claim.getDueAt()).isEqualTo(OLD_DUE);
        }
    }

    @Nested
    class Evidence {

        StatusChange appeal() {
            return new StatusChange(ClaimStatus.IN_REVIEW, "Appeal with dated photos", null, null, null);
        }

        @Test
        void reopenRejectedWithNoDocumentNeedsEvidence() {
            Claim claim = claim(ClaimStatus.REJECTED);
            assertThatThrownBy(() -> claim.changeStatus(appeal(), "Jordan Lee", NOW, null))
                    .isInstanceOf(EvidenceRequiredException.class);
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.REJECTED);
            assertThat(claim.getDueAt()).isEqualTo(OLD_DUE);
        }

        @Test
        void documentFromBeforeTheRejectionDoesNotCount() {
            Claim claim = claim(ClaimStatus.REJECTED);
            assertThatThrownBy(() -> claim.changeStatus(appeal(), "Jordan Lee", NOW, REJECTED_AT.minusSeconds(1)))
                    .isInstanceOf(EvidenceRequiredException.class);
        }

        @Test
        void documentAtTheRejectionTimeDoesNotCount() {
            Claim claim = claim(ClaimStatus.REJECTED);
            assertThatThrownBy(() -> claim.changeStatus(appeal(), "Jordan Lee", NOW, REJECTED_AT))
                    .isInstanceOf(EvidenceRequiredException.class);
        }

        @Test
        void documentAfterTheRejectionAllowsReopening() {
            Claim claim = claim(ClaimStatus.REJECTED);
            claim.changeStatus(appeal(), "Jordan Lee", NOW, REJECTED_AT.plusNanos(1_000));
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.IN_REVIEW);
        }

        @Test
        void rejectingRecordsTheRejectionTime() {
            Claim claim = claim(ClaimStatus.IN_REVIEW);
            assertThat(claim.getRejectedAt()).isNull();
            claim.changeStatus(new StatusChange(ClaimStatus.REJECTED, "Not covered", null, null, null),
                    "Jordan Lee", NOW, null);
            assertThat(claim.getRejectedAt()).isEqualTo(NOW);
        }

        @Test
        void evidenceMustPostDateTheLatestRejection() {
            // Rejected, reopened with evidence, then rejected again: the old document no longer counts.
            Claim claim = claim(ClaimStatus.REJECTED);
            Instant firstDocument = NOW.minus(Duration.ofHours(1));
            claim.changeStatus(appeal(), "Jordan Lee", NOW.minus(Duration.ofMinutes(50)), firstDocument);
            claim.changeStatus(new StatusChange(ClaimStatus.REJECTED, "Still not covered", null, null, null),
                    "Jordan Lee", NOW.minus(Duration.ofMinutes(30)), firstDocument);

            assertThatThrownBy(() -> claim.changeStatus(appeal(), "Jordan Lee", NOW, firstDocument))
                    .isInstanceOf(EvidenceRequiredException.class);

            claim.changeStatus(appeal(), "Jordan Lee", NOW, NOW.minus(Duration.ofMinutes(10)));
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.IN_REVIEW);
        }

        @Test
        void missingReasonIsReportedBeforeMissingEvidence() {
            Claim claim = claim(ClaimStatus.REJECTED);
            assertThatThrownBy(() -> claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, null, null, null, null),
                    "Jordan Lee", NOW, null))
                    .isInstanceOf(ValidationFailedException.class);
        }

        @Test
        void reopeningSettledNeedsNoDocument() {
            Claim claim = claim(ClaimStatus.SETTLED);
            claim.changeStatus(new StatusChange(ClaimStatus.IN_REVIEW, "Hidden damage", null, "Claims Manager",
                    new BigDecimal("12000.00")), "Jordan Lee", NOW, null);
            assertThat(claim.getStatus()).isEqualTo(ClaimStatus.IN_REVIEW);
        }
    }

    @Nested
    class Estimate {

        @Test
        void updatesEstimateAndRecordsEvent() {
            Claim claim = claim(ClaimStatus.IN_REVIEW);
            ClaimEvent event = claim.updateEstimate(new BigDecimal("9500.00"), "Jordan Lee", NOW);
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo("9500.00");
            assertThat(claim.getUpdatedAt()).isEqualTo(NOW);
            assertThat(event.getType()).isEqualTo(ClaimEventType.ESTIMATE_UPDATED);
            assertThat(event.getDetail()).isEqualTo("Estimate changed from 8900.00 GBP to 9500.00 GBP");
        }

        @Test
        void rejectsNegativeEstimate() {
            assertThatThrownBy(() -> claim(ClaimStatus.IN_REVIEW).updateEstimate(new BigDecimal("-1"), "Jordan Lee", NOW))
                    .isInstanceOf(ValidationFailedException.class);
        }

        @ParameterizedTest(name = "{0} claim cannot change its estimate")
        @EnumSource(value = ClaimStatus.class, names = {"REJECTED", "SETTLED"})
        void closedClaimMustBeReopenedFirst(ClaimStatus closed) {
            Claim claim = claim(closed);
            assertThatThrownBy(() -> claim.updateEstimate(new BigDecimal("9500.00"), "Jordan Lee", NOW))
                    .isInstanceOf(ClaimClosedException.class)
                    .hasMessageContaining("Reopen it");
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo(ESTIMATE);
            assertThat(claim.getUpdatedAt()).isNotEqualTo(NOW);
        }

        @ParameterizedTest(name = "{0} claim can change its estimate")
        @EnumSource(value = ClaimStatus.class, names = {"NEW", "IN_REVIEW", "AWAITING_INFO", "APPROVED"})
        void openClaimCanChangeEstimate(ClaimStatus open) {
            Claim claim = claim(open);
            claim.updateEstimate(new BigDecimal("9500.00"), "Jordan Lee", NOW);
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo("9500.00");
        }

        @Test
        void rejectsEstimateBelowPaid() {
            Claim claim = claim(ClaimStatus.APPROVED);
            assertThatThrownBy(() -> claim.updateEstimate(new BigDecimal("2499.99"), "Jordan Lee", NOW))
                    .isInstanceOf(ValidationFailedException.class)
                    .hasMessageContaining("cannot be lower than the amount already paid, 2500.00 GBP");
            assertThat(claim.getEstimatedTotalCost()).isEqualByComparingTo(ESTIMATE);
        }

        @Test
        void allowsEstimateEqualToPaid() {
            Claim claim = claim(ClaimStatus.APPROVED);
            claim.updateEstimate(PAID, "Jordan Lee", NOW);
            assertThat(claim.outstandingExposure()).isEqualByComparingTo("0");
        }
    }
}
