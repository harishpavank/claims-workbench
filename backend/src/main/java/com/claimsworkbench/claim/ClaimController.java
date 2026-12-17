package com.claimsworkbench.claim;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.claimsworkbench.common.PageResponse;

@RestController
@RequestMapping("/api/v1/claims")
public class ClaimController {

    private final ClaimQueryService queries;
    private final ClaimCommandService commands;

    public ClaimController(ClaimQueryService queries, ClaimCommandService commands) {
        this.queries = queries;
        this.commands = commands;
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

    @PostMapping("/{id}/status-transitions")
    public ClaimDetail changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request) {
        return commands.changeStatus(id, request);
    }

    @PatchMapping("/{id}/estimate")
    public ClaimDetail updateEstimate(@PathVariable Long id, @Valid @RequestBody EstimateUpdateRequest request) {
        return commands.updateEstimate(id, request);
    }

    @GetMapping("/{id}/events")
    public List<ClaimEventView> events(@PathVariable Long id) {
        return commands.events(id);
    }
}
