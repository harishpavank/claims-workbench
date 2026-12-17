package com.claimsworkbench.claim;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.claimsworkbench.common.NotFoundException;
import com.claimsworkbench.common.PageResponse;

@Service
@Transactional(readOnly = true)
public class ClaimQueryService {

    private final ClaimRepository claims;
    private final Clock clock;

    public ClaimQueryService(ClaimRepository claims, Clock clock) {
        this.claims = claims;
        this.clock = clock;
    }

    public PageResponse<ClaimListItem> caseload(ClaimStatus status, String market, LineOfBusiness lineOfBusiness,
                                                String q, int page, int size) {
        String marketFilter = isBlank(market) ? null : market.trim().toUpperCase(Locale.ROOT);
        String search = isBlank(q) ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        Instant now = clock.instant();
        return PageResponse.of(
                claims.findCaseload(status, marketFilter, lineOfBusiness, search, ClaimStatus.CLOSED,
                        PageRequest.of(page, size)),
                claim -> ClaimListItem.from(claim, now));
    }

    public ClaimDetail detail(Long id) {
        return claims.findDetailById(id)
                .map(claim -> ClaimDetail.from(claim, clock.instant()))
                .orElseThrow(() -> new NotFoundException("Claim " + id + " was not found."));
    }

    public ClaimSummary summary() {
        Map<ClaimStatus, Long> counts = new EnumMap<>(ClaimStatus.class);
        for (ClaimStatus status : ClaimStatus.values()) {
            counts.put(status, 0L);
        }
        claims.countByStatus().forEach(row -> counts.put(row.getStatus(), row.getTotal()));

        long overdue = claims.countOverdue(ClaimStatus.CLOSED, clock.instant());

        List<ClaimSummary.CurrencyExposure> exposure = claims.exposureByCurrency(ClaimStatus.CLOSED).stream()
                .map(row -> new ClaimSummary.CurrencyExposure(
                        row.getCurrency(), row.getOutstandingExposure().setScale(2, RoundingMode.UNNECESSARY)))
                .toList();

        return new ClaimSummary(counts, overdue, exposure, claims.findMarkets());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
