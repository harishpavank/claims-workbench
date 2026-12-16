package com.claimsworkbench.claim;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.claimsworkbench.common.PageResponse;

@RestController
@RequestMapping("/api/v1/claims")
public class ClaimController {

    private final ClaimQueryService queries;

    public ClaimController(ClaimQueryService queries) {
        this.queries = queries;
    }

    @GetMapping
    public PageResponse<ClaimListItem> list(
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(required = false) String market,
            @RequestParam(required = false) LineOfBusiness lineOfBusiness,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queries.caseload(status, market, lineOfBusiness, q, page, size);
    }

    @GetMapping("/summary")
    public ClaimSummary summary() {
        return queries.summary();
    }

    @GetMapping("/{id}")
    public ClaimDetail detail(@PathVariable Long id) {
        return queries.detail(id);
    }
}
