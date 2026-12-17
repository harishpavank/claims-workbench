package com.claimsworkbench.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Two saves that both pass the explicit version check: the second is stopped by {@code @Version}
 * and gets the same 409 STALE_VERSION, and nothing from it is saved.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConcurrentSaveTest {

    static final long CLAIM = 9; // CLM-100009, IN_REVIEW, version 0

    @Autowired MockMvc mvc;
    @Autowired ClaimRepository claims;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager txManager;

    @AfterEach
    void restoreSeedVersion() {
        jdbc.update("UPDATE claim SET version = 0 WHERE id = ?", CLAIM);
    }

    @Test
    void versionConflictOnSaveIs409AndRollsBack() {
        int eventsBefore = countEvents();

        TransactionTemplate request = new TransactionTemplate(txManager);
        TransactionTemplate otherUser = new TransactionTemplate(txManager);
        otherUser.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        request.executeWithoutResult(tx -> {
            // This request has read the claim at version 0...
            assertThat(claims.findById(CLAIM)).get().extracting(Claim::getVersion).isEqualTo(0L);
            // ...then someone else saves first.
            otherUser.executeWithoutResult(other ->
                    jdbc.update("UPDATE claim SET version = version + 1 WHERE id = ?", CLAIM));

            try {
                mvc.perform(patch("/api/v1/claims/{id}/estimate", CLAIM)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"estimatedTotalCost\": 99000.00, \"version\": 0}"))
                        .andExpect(status().isConflict())
                        .andExpect(jsonPath("$.code").value("STALE_VERSION"))
                        // The explicit check passed; the save itself was refused.
                        .andExpect(result -> assertThat(result.getResolvedException())
                                .isInstanceOf(OptimisticLockingFailureException.class));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            tx.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("SELECT estimated_total_cost FROM claim WHERE id = ?",
                java.math.BigDecimal.class, CLAIM)).isEqualByComparingTo("96000.00");
        assertThat(countEvents()).isEqualTo(eventsBefore);
    }

    private int countEvents() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM claim_event WHERE claim_id = ?", Integer.class, CLAIM);
    }
}
