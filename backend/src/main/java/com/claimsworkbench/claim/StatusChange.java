package com.claimsworkbench.claim;

import java.math.BigDecimal;

/**
 * A requested status change. Which optional fields are required depends on the move (DESIGN.md section 4).
 *
 * @param paidAmount         total paid to date; only when settling
 * @param authorisedBy       approver; required to reopen a settled claim, optional to reopen a rejected one
 * @param estimatedTotalCost new estimate; only when reopening a settled claim
 */
public record StatusChange(
        ClaimStatus toStatus,
        String reason,
        BigDecimal paidAmount,
        String authorisedBy,
        BigDecimal estimatedTotalCost) {
}
