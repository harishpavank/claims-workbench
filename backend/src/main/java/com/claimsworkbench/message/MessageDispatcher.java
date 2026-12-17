package com.claimsworkbench.message;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends due PENDING messages. Sending happens outside any transaction, so a slow sender holds no database
 * locks. Known limit (DESIGN.md section 6): if the app stops after sending but before saving SENT, the
 * message is sent again.
 */
@Component
public class MessageDispatcher {

    private static final Logger log = LoggerFactory.getLogger(MessageDispatcher.class);

    private final MessageRepository messages;
    private final MessageSender sender;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final Duration retryBaseDelay;

    public MessageDispatcher(MessageRepository messages, MessageSender sender, PlatformTransactionManager txManager,
                             Clock clock, @Value("${app.messages.retry-base-delay}") Duration retryBaseDelay) {
        this.messages = messages;
        this.sender = sender;
        this.transaction = new TransactionTemplate(txManager);
        this.clock = clock;
        this.retryBaseDelay = retryBaseDelay;
    }

    @Scheduled(fixedDelayString = "${app.messages.poll-interval}")
    public void dispatchDue() {
        messages.findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
                MessageStatus.PENDING, clock.instant()).forEach(this::dispatch);
    }

    private void dispatch(RepairerMessage message) {
        RuntimeException failure = null;
        try {
            sender.send(message);
        } catch (RuntimeException e) {
            failure = e;
        }
        Instant now = clock.instant();
        RuntimeException error = failure;
        transaction.executeWithoutResult(status -> messages.findById(message.getId())
                .filter(stored -> stored.getStatus() == MessageStatus.PENDING)
                .ifPresent(stored -> {
                    if (error == null) {
                        stored.markSent(now);
                    } else {
                        stored.markAttemptFailed(now, retryBaseDelay);
                        log.warn("Message {} attempt {} of {} failed: {}", stored.getId(), stored.getAttempts(),
                                RepairerMessage.MAX_ATTEMPTS, error.getMessage());
                    }
                }));
    }
}
