package com.claimsworkbench.claim;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusChangeRequest(
        @NotNull ClaimStatus toStatus,
        @Size(max = 2000) String reason,
        @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal paidAmount,
        @Size(max = 200) String authorisedBy,
        @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal estimatedTotalCost,
        @NotNull Long version) {

    StatusChange toChange() {
        return new StatusChange(toStatus, reason, paidAmount, authorisedBy, estimatedTotalCost);
    }
}
