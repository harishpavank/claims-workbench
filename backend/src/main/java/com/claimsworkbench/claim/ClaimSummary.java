package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Exposure is listed per currency and never added across currencies. markets lists every market code
 * that has a policy, sorted, so the frontend can offer them without a copy of its own.
 */
public record ClaimSummary(
        Map<ClaimStatus, Long> countsByStatus,
        long overdueCount,
        List<CurrencyExposure> exposureByCurrency,
        List<String> markets) {

    public record CurrencyExposure(String currency, BigDecimal outstandingExposure) {
    }
}
