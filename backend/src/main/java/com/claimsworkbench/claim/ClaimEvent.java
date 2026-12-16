package com.claimsworkbench.claim;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Append-only timeline entry. There are no setters: an event is never changed once written. */
@Entity
@Table(name = "claim_event")
public class ClaimEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_id", nullable = false, updatable = false)
    private Long claimId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ClaimEventType type;

    @Column(nullable = false, updatable = false)
    private String actor;

    @Column(length = 4000, updatable = false)
    private String detail;

    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    protected ClaimEvent() {
    }

    public ClaimEvent(Long claimId, ClaimEventType type, String actor, String detail, Instant occurredAt) {
        this.claimId = claimId;
        this.type = type;
        this.actor = actor;
        this.detail = detail;
        this.occurredAt = occurredAt;
    }

    public Long getId() { return id; }
    public Long getClaimId() { return claimId; }
    public ClaimEventType getType() { return type; }
    public String getActor() { return actor; }
    public String getDetail() { return detail; }
    public Instant getOccurredAt() { return occurredAt; }
}
