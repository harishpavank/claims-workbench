package com.claimsworkbench.claim;

import java.time.Instant;

public record ClaimEventView(Long id, ClaimEventType type, String actor, String detail, Instant occurredAt) {

    static ClaimEventView from(ClaimEvent event) {
        return new ClaimEventView(event.getId(), event.getType(), event.getActor(), event.getDetail(),
                event.getOccurredAt());
    }
}
