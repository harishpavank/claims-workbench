package com.claimsworkbench.message;

import java.time.Instant;

public record MessageView(
        Long id,
        Long claimId,
        String clientRequestId,
        String repairerName,
        String body,
        MessageStatus status,
        int attempts,
        Instant nextAttemptAt,
        Instant createdAt,
        Instant sentAt) {

    static MessageView from(RepairerMessage m) {
        return new MessageView(m.getId(), m.getClaimId(), m.getClientRequestId(), m.getRepairerName(), m.getBody(),
                m.getStatus(), m.getAttempts(), m.getNextAttemptAt(), m.getCreatedAt(), m.getSentAt());
    }
}
