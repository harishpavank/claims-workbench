package com.claimsworkbench.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.claimsworkbench.document.TestFiles;
import com.jayway.jsonpath.JsonPath;

/** Each test runs in a transaction that is rolled back, so the seed data is the same for every test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClaimChangeApiTest {

    // Seed claims used here (V2__seed_data.sql)
    static final int NEW_CLAIM = 1;          // CLM-100001, NEW
    static final int IN_REVIEW_CLAIM = 5;    // CLM-100005, IN_REVIEW
    static final int REJECTED_CLAIM = 16;    // CLM-100016, REJECTED
    static final int SETTLED_CLAIM = 18;     // CLM-100018, SETTLED, GBP, estimate = paid = 15600.00
    static final int APPROVED_PAID_CLAIM = 13; // CLM-100013, APPROVED, GBP, estimate 8900.00, paid 2500.00

    @Autowired
    MockMvc mvc;

    ResultActions transition(int id, String json) throws Exception {
        return mvc.perform(post("/api/v1/claims/{id}/status-transitions", id)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    void uploadEvidence(int id) throws Exception {
        mvc.perform(multipart("/api/v1/claims/{id}/documents", id).file(TestFiles.pdf("evidence.pdf")))
                .andExpect(status().isCreated());
    }

    ResultActions estimate(int id, String json) throws Exception {
        return mvc.perform(patch("/api/v1/claims/{id}/estimate", id)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // ---- 409 STALE_VERSION ----

    @Test
    void staleVersionOnStatusChangeIs409() throws Exception {
        transition(NEW_CLAIM, """
                {"toStatus": "IN_REVIEW", "version": 3}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("STALE_VERSION"))
                .andExpect(jsonPath("$.title").value("Claim was changed by someone else"))
                .andExpect(jsonPath("$.detail").value("Refresh to see the latest version, then try again."));

        mvc.perform(get("/api/v1/claims/{id}", NEW_CLAIM))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void secondSaveWithTheSameVersionIs409() throws Exception {
        transition(NEW_CLAIM, """
                {"toStatus": "IN_REVIEW", "version": 0}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.allowedTransitions[0]").value("AWAITING_INFO"));

        estimate(NEW_CLAIM, """
                {"estimatedTotalCost": 4000.00, "version": 0}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));

        transition(NEW_CLAIM, """
                {"toStatus": "AWAITING_INFO", "reason": "Need photos", "version": 0}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));

        mvc.perform(get("/api/v1/claims/{id}", NEW_CLAIM))
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.estimatedTotalCost").value(3200.00));
    }

    // ---- 422 ILLEGAL_TRANSITION ----

    @Test
    void moveNotInTheRulesIs422() throws Exception {
        transition(NEW_CLAIM, """
                {"toStatus": "APPROVED", "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"))
                .andExpect(jsonPath("$.detail", containsString("from NEW to APPROVED")));

        transition(SETTLED_CLAIM, """
                {"toStatus": "APPROVED", "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));

        mvc.perform(get("/api/v1/claims/{id}", NEW_CLAIM))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void moveToTheSameStatusIs422() throws Exception {
        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "IN_REVIEW", "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
    }

    // ---- 400 VALIDATION_FAILED ----

    @Test
    void missingReasonIs400() throws Exception {
        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "REJECTED", "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail", containsString("reason is required")));
    }

    @Test
    void missingVersionOrUnknownStatusIs400() throws Exception {
        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "APPROVED"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail", containsString("version")));

        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "CLOSED", "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        estimate(IN_REVIEW_CLAIM, """
                {"estimatedTotalCost": -5, "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void unknownClaimIs404() throws Exception {
        transition(9999, """
                {"toStatus": "IN_REVIEW", "version": 0}""")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mvc.perform(get("/api/v1/claims/9999/events"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ---- Reopening ----

    @Test
    void reopenSettledClaim() throws Exception {
        String body = transition(SETTLED_CLAIM, """
                {
                  "toStatus": "IN_REVIEW",
                  "reason": "Hidden chassis damage found by the repairer",
                  "authorisedBy": "Claims Manager",
                  "estimatedTotalCost": 18000.00,
                  "version": 0
                }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.paidAmount").value(15600.00))
                .andExpect(jsonPath("$.estimatedTotalCost").value(18000.00))
                .andExpect(jsonPath("$.outstandingExposure").value(2400.00))
                .andExpect(jsonPath("$.overdue").value(false))
                .andReturn().getResponse().getContentAsString();

        Instant dueAt = Instant.parse(JsonPath.read(body, "$.dueAt"));
        assertThat(dueAt).isCloseTo(Instant.now().plus(Duration.ofDays(5)), within(1, ChronoUnit.MINUTES));

        mvc.perform(get("/api/v1/claims/{id}/events", SETTLED_CLAIM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("CLAIM_REOPENED"))
                .andExpect(jsonPath("$[0].actor").value("Jordan Lee"))
                .andExpect(jsonPath("$[0].detail", allOf(
                        containsString("Reopened from SETTLED"),
                        containsString("Hidden chassis damage found by the repairer"),
                        containsString("authorised by: Claims Manager"),
                        containsString("new estimate: 18000.00 GBP"))));
    }

    @Test
    void reopenSettledClaimWithoutRequiredFieldsIs400AndChangesNothing() throws Exception {
        transition(SETTLED_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Recheck", "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail", allOf(
                        containsString("authorisedBy is required"),
                        containsString("estimatedTotalCost is required"))));

        transition(SETTLED_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Recheck", "authorisedBy": "Claims Manager",
                 "estimatedTotalCost": 15000.00, "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("cannot be lower than the amount already paid")));

        mvc.perform(get("/api/v1/claims/{id}", SETTLED_CLAIM))
                .andExpect(jsonPath("$.status").value("SETTLED"))
                .andExpect(jsonPath("$.version").value(0));
        mvc.perform(get("/api/v1/claims/{id}/events", SETTLED_CLAIM))
                .andExpect(jsonPath("$[0].type").value("STATUS_CHANGED"));
    }

    @Test
    void reopenRejectedClaimOnAppeal() throws Exception {
        uploadEvidence(REJECTED_CLAIM);
        transition(REJECTED_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Appeal with dated photos", "version": 0}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.outstandingExposure").value(3600.00));

        mvc.perform(get("/api/v1/claims/{id}/events", REJECTED_CLAIM))
                .andExpect(jsonPath("$[0].type").value("CLAIM_REOPENED"))
                .andExpect(jsonPath("$[0].detail").value("Reopened from REJECTED; reason: Appeal with dated photos"));
    }

    // ---- Evidence rule ----

    @Test
    void reopenRejectedClaimWithoutNewDocumentIs422() throws Exception {
        transition(REJECTED_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Appeal", "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("EVIDENCE_REQUIRED"));

        mvc.perform(get("/api/v1/claims/{id}", REJECTED_CLAIM))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void documentUploadedBeforeTheRejectionDoesNotCount() throws Exception {
        uploadEvidence(IN_REVIEW_CLAIM);
        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "REJECTED", "reason": "Not covered", "version": 0}""")
                .andExpect(status().isOk());

        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Appeal", "version": 1}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_REQUIRED"));

        uploadEvidence(IN_REVIEW_CLAIM);
        transition(IN_REVIEW_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Appeal", "version": 1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
    }

    // ---- Estimate and timeline ----

    @Test
    void updateEstimateRecordsEvent() throws Exception {
        estimate(IN_REVIEW_CLAIM, """
                {"estimatedTotalCost": 45500.00, "version": 0}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTotalCost").value(45500.00))
                .andExpect(jsonPath("$.outstandingExposure").value(45500.00))
                .andExpect(jsonPath("$.version").value(1));

        mvc.perform(get("/api/v1/claims/{id}/events", IN_REVIEW_CLAIM))
                .andExpect(jsonPath("$[0].type").value("ESTIMATE_UPDATED"))
                .andExpect(jsonPath("$[0].detail").value("Estimate changed from 42000.00 GBP to 45500.00 GBP"));
    }

    @Test
    void estimateOnClosedClaimIs422ClaimClosed() throws Exception {
        estimate(SETTLED_CLAIM, """
                {"estimatedTotalCost": 18000.00, "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("CLAIM_CLOSED"))
                .andExpect(jsonPath("$.detail", containsString("Reopen it")));

        estimate(REJECTED_CLAIM, """
                {"estimatedTotalCost": 1000.00, "version": 0}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CLAIM_CLOSED"));

        mvc.perform(get("/api/v1/claims/{id}", SETTLED_CLAIM))
                .andExpect(jsonPath("$.estimatedTotalCost").value(15600.00))
                .andExpect(jsonPath("$.version").value(0));
        mvc.perform(get("/api/v1/claims/{id}/events", SETTLED_CLAIM))
                .andExpect(jsonPath("$[0].type").value("STATUS_CHANGED"));
    }

    @Test
    void estimateAfterReopeningIsAllowed() throws Exception {
        uploadEvidence(REJECTED_CLAIM);
        transition(REJECTED_CLAIM, """
                {"toStatus": "IN_REVIEW", "reason": "Appeal with dated photos", "version": 0}""")
                .andExpect(status().isOk());

        estimate(REJECTED_CLAIM, """
                {"estimatedTotalCost": 4100.00, "version": 1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTotalCost").value(4100.00))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void estimateBelowPaidIs400() throws Exception {
        estimate(APPROVED_PAID_CLAIM, """
                {"estimatedTotalCost": 2000.00, "version": 0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail", containsString("cannot be lower than the amount already paid")));

        mvc.perform(get("/api/v1/claims/{id}", APPROVED_PAID_CLAIM))
                .andExpect(jsonPath("$.estimatedTotalCost").value(8900.00))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void eventsAreNewestFirst() throws Exception {
        mvc.perform(get("/api/v1/claims/{id}/events", IN_REVIEW_CLAIM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$[1].type").value("CLAIM_RECEIVED"));
    }
}
