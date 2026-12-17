package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    /** Caseload order: open claims first, then earliest dueAt, then id so paging is stable. */
    @Query(value = """
            select c from Claim c
              join fetch c.policy p
              join fetch c.claimant cl
            where (:status is null or c.status = :status)
              and (:market is null or upper(p.market) = :market)
              and (:lineOfBusiness is null or p.lineOfBusiness = :lineOfBusiness)
              and (:q is null
                   or lower(c.claimNumber) like :q
                   or lower(cl.fullName) like :q
                   or lower(p.policyNumber) like :q)
            order by case when c.status in :closed then 1 else 0 end, c.dueAt asc, c.id asc
            """,
            countQuery = """
            select count(c) from Claim c
              join c.policy p
              join c.claimant cl
            where (:status is null or c.status = :status)
              and (:market is null or upper(p.market) = :market)
              and (:lineOfBusiness is null or p.lineOfBusiness = :lineOfBusiness)
              and (:q is null
                   or lower(c.claimNumber) like :q
                   or lower(cl.fullName) like :q
                   or lower(p.policyNumber) like :q)
            """)
    Page<Claim> findCaseload(@Param("status") ClaimStatus status,
                             @Param("market") String market,
                             @Param("lineOfBusiness") LineOfBusiness lineOfBusiness,
                             @Param("q") String q,
                             @Param("closed") Collection<ClaimStatus> closed,
                             Pageable pageable);

    @Query("select c from Claim c join fetch c.policy join fetch c.claimant where c.id = :id")
    Optional<Claim> findDetailById(@Param("id") Long id);

    @Query("select c.status as status, count(c) as total from Claim c group by c.status")
    List<StatusCount> countByStatus();

    @Query("select count(c) from Claim c where c.status not in :closed and c.dueAt < :now")
    long countOverdue(@Param("closed") Collection<ClaimStatus> closed, @Param("now") Instant now);

    @Query("""
            select p.currency as currency,
                   sum(case when c.estimatedTotalCost > c.paidAmount
                            then c.estimatedTotalCost - c.paidAmount
                            else 0 end) as outstandingExposure
            from Claim c join c.policy p
            where c.status not in :closed
            group by p.currency
            order by p.currency
            """)
    List<CurrencyExposure> exposureByCurrency(@Param("closed") Collection<ClaimStatus> closed);

    /** Every market code that has a policy, sorted, for the caseload's market filter. */
    @Query("select distinct p.market from Policy p order by p.market")
    List<String> findMarkets();

    interface StatusCount {
        ClaimStatus getStatus();
        long getTotal();
    }

    interface CurrencyExposure {
        String getCurrency();
        BigDecimal getOutstandingExposure();
    }
}
