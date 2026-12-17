package com.claimsworkbench.message;

import java.time.Clock;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.claimsworkbench.claim.Claim;
import com.claimsworkbench.claim.ClaimEvent;
import com.claimsworkbench.claim.ClaimEventRepository;
import com.claimsworkbench.claim.ClaimEventType;
import com.claimsworkbench.claim.ClaimRepository;
import com.claimsworkbench.common.NotFoundException;
import com.claimsworkbench.common.ValidationFailedException;

/** Saves messages synchronously; MessageDispatcher sends them in the background (DESIGN.md section 6). */
@Service
public class MessageService {

    private final MessageRepository messages;
    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public MessageService(MessageRepository messages, ClaimRepository claims, ClaimEventRepository events,
                          PlatformTransactionManager txManager, Clock clock) {
        this.messages = messages;
        this.claims = claims;
        this.events = events;
        this.transaction = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    /**
     * Saves a PENDING message and its MESSAGE_QUEUED event in one transaction. A repeated clientRequestId on the
     * same claim returns the first message and adds no event, so a double click sends one message. The unique
     * constraint settles two requests that arrive together: the losing transaction, event included, rolls back.
     */
    public MessageView queue(Long claimId, QueueMessageRequest request) {
        Claim claim = claims.findById(claimId)
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " was not found."));
        String clientRequestId = request.clientRequestId().trim();
        return messages.findByClientRequestId(clientRequestId)
                .map(existing -> firstMessage(existing, claimId))
                .orElseGet(() -> save(claim, clientRequestId, request));
    }

    public List<MessageView> list(Long claimId) {
        requireClaim(claimId);
        return messages.findByClaimIdOrderByCreatedAtDescIdDesc(claimId).stream().map(MessageView::from).toList();
    }

    @Transactional
    public MessageView retry(Long messageId) {
        RepairerMessage message = messages.findById(messageId)
                .orElseThrow(() -> new NotFoundException("Message " + messageId + " was not found."));
        message.retry(clock.instant());
        return MessageView.from(message);
    }

    private MessageView save(Claim claim, String clientRequestId, QueueMessageRequest request) {
        Long claimId = claim.getId();
        try {
            return transaction.execute(status -> {
                RepairerMessage message = messages.saveAndFlush(new RepairerMessage(claimId, clientRequestId,
                        request.repairerName().trim(), request.body(), clock.instant()));
                events.save(new ClaimEvent(claimId, ClaimEventType.MESSAGE_QUEUED, claim.getAdjusterName(),
                        "To: " + message.getRepairerName(), message.getCreatedAt()));
                return MessageView.from(message);
            });
        } catch (DataIntegrityViolationException e) {
            // Another request with the same clientRequestId was saved first.
            return messages.findByClientRequestId(clientRequestId)
                    .map(existing -> firstMessage(existing, claimId))
                    .orElseThrow(() -> e);
        }
    }

    private static MessageView firstMessage(RepairerMessage existing, Long claimId) {
        if (!existing.getClaimId().equals(claimId)) {
            throw new ValidationFailedException("clientRequestId is already used by a message on another claim.");
        }
        return MessageView.from(existing);
    }

    private void requireClaim(Long claimId) {
        if (!claims.existsById(claimId)) {
            throw new NotFoundException("Claim " + claimId + " was not found.");
        }
    }
}
