package com.claimsworkbench.claim;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.claimsworkbench.common.NotFoundException;
import com.claimsworkbench.common.StaleVersionException;
import com.claimsworkbench.document.DocumentRepository;

/**
 * Claim changes. Each change and its ClaimEvent are saved in one transaction. The client's version is
 * compared with the stored one first; {@code @Version} still catches two saves that pass that check at once.
 */
@Service
@Transactional
public class ClaimCommandService {

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final DocumentRepository documents;
    private final Clock clock;

    public ClaimCommandService(ClaimRepository claims, ClaimEventRepository events, DocumentRepository documents,
                               Clock clock) {
        this.claims = claims;
        this.events = events;
        this.documents = documents;
        this.clock = clock;
    }

    public ClaimDetail changeStatus(Long id, StatusChangeRequest request) {
        Claim claim = load(id, request.version());
        Instant now = clock.instant();
        ClaimEvent event = claim.changeStatus(request.toChange(), claim.getAdjusterName(), now,
                documents.findLatestUploadedAt(id));
        return save(claim, event, now);
    }

    public ClaimDetail updateEstimate(Long id, EstimateUpdateRequest request) {
        Claim claim = load(id, request.version());
        Instant now = clock.instant();
        ClaimEvent event = claim.updateEstimate(request.estimatedTotalCost(), claim.getAdjusterName(), now);
        return save(claim, event, now);
    }

    @Transactional(readOnly = true)
    public List<ClaimEventView> events(Long claimId) {
        if (!claims.existsById(claimId)) {
            throw notFound(claimId);
        }
        return events.findByClaimIdOrderByOccurredAtDescIdDesc(claimId).stream()
                .map(ClaimEventView::from)
                .toList();
    }

    private Claim load(Long id, long clientVersion) {
        Claim claim = claims.findDetailById(id).orElseThrow(() -> notFound(id));
        if (claim.getVersion() != clientVersion) {
            throw new StaleVersionException(clientVersion, claim.getVersion());
        }
        return claim;
    }

    private ClaimDetail save(Claim claim, ClaimEvent event, Instant now) {
        events.save(event);
        // Flush here so a @Version conflict surfaces inside this call and the whole transaction rolls back.
        claims.saveAndFlush(claim);
        return ClaimDetail.from(claim, now);
    }

    private static NotFoundException notFound(Long id) {
        return new NotFoundException("Claim " + id + " was not found.");
    }
}
