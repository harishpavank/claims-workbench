package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Exposure is listed per currency and never added across currencies. */
public record ClaimSummary(
        Map<ClaimStatus, Long> countsByStatus,
        long overdueCount,
        List<CurrencyExposure> exposureByCurrency) {

    public record CurrencyExposure(String currency, BigDecimal outstandingExposure) {
    }
}
