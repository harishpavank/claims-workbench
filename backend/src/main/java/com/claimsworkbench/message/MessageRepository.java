package com.claimsworkbench.message;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<RepairerMessage, Long> {

    Optional<RepairerMessage> findByClientRequestId(String clientRequestId);

    List<RepairerMessage> findByClaimIdOrderByCreatedAtDescIdDesc(Long claimId);

    /** The next messages due to be sent, oldest due first. */
    List<RepairerMessage> findTop20ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
            MessageStatus status, Instant now);
}
