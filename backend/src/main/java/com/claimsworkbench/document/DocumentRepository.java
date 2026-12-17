package com.claimsworkbench.document;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByClaimIdOrderByUploadedAtDescIdDesc(Long claimId);

    /** When the claim's newest document was uploaded, or null if it has none. */
    @Query("select max(d.uploadedAt) from Document d where d.claimId = :claimId")
    Instant findLatestUploadedAt(@Param("claimId") Long claimId);
}
