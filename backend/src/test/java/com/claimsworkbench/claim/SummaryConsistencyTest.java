package com.claimsworkbench.claim;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * The overdue and exposure rules live in Claim and again in the summary queries in ClaimRepository.
 * This test checks that both give the same answers, so the two cannot drift apart.
 * Each test runs in a transaction that is rolled back.
 */
@SpringBootTest
@Transactional
class SummaryConsistencyTest {

    @Autowired ClaimQueryService queries;
    @Autowired ClaimRepository claims;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;

    @Test
    void summaryMatchesClaimRulesOnSeedData() {
        assertSummaryMatchesClaimRules();
    }

    @Test
    void summaryMatchesClaimRulesOnEdgeCases() {
        // Open claim paid more than its estimate: exposure must be zero, not negative.
        jdbc.update("UPDATE claim SET paid_amount = estimated_total_cost + 100 WHERE claim_number = 'CLM-100006'");
        // Open claim only just overdue.
        jdbc.update("UPDATE claim SET due_at = CURRENT_TIMESTAMP - INTERVAL '1' SECOND WHERE claim_number = 'CLM-100003'");
        // Open claim due later today: not overdue.
        jdbc.update("UPDATE claim SET due_at = CURRENT_TIMESTAMP + INTERVAL '1' HOUR WHERE claim_number = 'CLM-100004'");
        // Closed claims with unpaid estimate and a past due date: no exposure and not overdue.
        jdbc.update("UPDATE claim SET estimated_total_cost = 9999.00 WHERE claim_number = 'CLM-100019'");
        jdbc.update("UPDATE claim SET estimated_total_cost = 250000.00 WHERE claim_number = 'CLM-100017'");
        // A currency whose only claim is closed.
        jdbc.update("UPDATE policy SET currency = 'CHF' WHERE policy_number = 'FR-PRP-30002'");
        jdbc.update("UPDATE claim SET status = 'SETTLED' WHERE claim_number = 'CLM-100012'");

        assertSummaryMatchesClaimRules();
    }

    private void assertSummaryMatchesClaimRules() {
        Instant now = clock.instant();
        List<Claim> all = claims.findAll();
        ClaimSummary summary = queries.summary();

        long overdue = all.stream().filter(claim -> claim.isOverdue(now)).count();
        Map<String, BigDecimal> exposure = all.stream().collect(Collectors.groupingBy(
                claim -> claim.getPolicy().getCurrency(), TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, Claim::outstandingExposure, BigDecimal::add)));
        Map<String, Long> counts = all.stream().collect(Collectors.groupingBy(
                claim -> claim.getStatus().name(), Collectors.counting()));

        assertThat(summary.overdueCount()).as("overdue count").isEqualTo(overdue);

        Map<String, BigDecimal> reported = summary.exposureByCurrency().stream().collect(Collectors.toMap(
                ClaimSummary.CurrencyExposure::currency, ClaimSummary.CurrencyExposure::outstandingExposure));
        // A currency with no exposure may be left out of the summary; treat a missing entry as zero.
        Set<String> currencies = new HashSet<>(exposure.keySet());
        currencies.addAll(reported.keySet());
        for (String currency : currencies) {
            assertThat(reported.getOrDefault(currency, BigDecimal.ZERO))
                    .as("exposure in %s", currency)
                    .isEqualByComparingTo(exposure.getOrDefault(currency, BigDecimal.ZERO));
        }

        for (ClaimStatus status : ClaimStatus.values()) {
            assertThat(summary.countsByStatus().get(status)).as("count of %s", status)
                    .isEqualTo(counts.getOrDefault(status.name(), 0L));
        }
        assertThat(all).hasSize(20);
    }
}
