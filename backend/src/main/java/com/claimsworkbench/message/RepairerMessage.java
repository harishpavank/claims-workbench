package com.claimsworkbench.message;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "repairer_message")
public class RepairerMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(nullable = false, unique = true)
    private String clientRequestId;

    @Column(nullable = false)
    private String repairerName;

    @Column(nullable = false, length = 4000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageStatus status;

    @Column(nullable = false)
    private int attempts;

    private Instant nextAttemptAt;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant sentAt;

    /** Sending is tried this many times before the message is marked FAILED. */
    public static final int MAX_ATTEMPTS = 3;

    protected RepairerMessage() {
    }

    /** A new message, PENDING and due to be sent at once. */
    public RepairerMessage(Long claimId, String clientRequestId, String repairerName, String body, Instant now) {
        this.claimId = claimId;
        this.clientRequestId = clientRequestId;
        this.repairerName = repairerName;
        this.body = body;
        this.status = MessageStatus.PENDING;
        this.attempts = 0;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public void markSent(Instant now) {
        requirePending();
        attempts++;
        status = MessageStatus.SENT;
        sentAt = now;
        nextAttemptAt = null;
    }

    /**
     * Records a failed attempt. Before the last attempt the next one waits longer each time:
     * baseDelay after the first failure, twice that after the second. After the last it is FAILED.
     */
    public void markAttemptFailed(Instant now, Duration baseDelay) {
        requirePending();
        attempts++;
        if (attempts >= MAX_ATTEMPTS) {
            status = MessageStatus.FAILED;
            nextAttemptAt = null;
        } else {
            nextAttemptAt = now.plus(baseDelay.multipliedBy(1L << (attempts - 1)));
        }
    }

    /**
     * Queues a FAILED message again with a fresh set of attempts. A message that is already PENDING is left as it
     * is, so a repeated retry request does no harm. A SENT message cannot be retried.
     */
    public void retry(Instant now) {
        switch (status) {
            case PENDING -> { }
            case SENT -> throw new MessageNotRetryableException(id);
            case FAILED -> {
                status = MessageStatus.PENDING;
                attempts = 0;
                nextAttemptAt = now;
            }
        }
    }

    private void requirePending() {
        if (status != MessageStatus.PENDING) {
            throw new IllegalStateException("Message " + id + " is " + status + ", not PENDING.");
        }
    }

    public Long getId() { return id; }
    public Long getClaimId() { return claimId; }
    public String getClientRequestId() { return clientRequestId; }
    public String getRepairerName() { return repairerName; }
    public String getBody() { return body; }
    public MessageStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
}
