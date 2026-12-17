package com.claimsworkbench.claim;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ClaimControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void caseloadPutsOverdueFirstAndClosedLast() throws Exception {
        mvc.perform(get("/api/v1/claims").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(20))
                .andExpect(jsonPath("$.items[0].claimNumber").value("CLM-100010"))
                .andExpect(jsonPath("$.items[0].overdue").value(true))
                .andExpect(jsonPath("$.items[14].status").value("AWAITING_INFO"))
                .andExpect(jsonPath("$.items[15:20].status",
                        everyItem(anyOf(equalTo("REJECTED"), equalTo("SETTLED")))));
    }

    @Test
    void caseloadFiltersAndPages() throws Exception {
        mvc.perform(get("/api/v1/claims").param("market", "gb").param("lineOfBusiness", "MOTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].claimNumber", contains("CLM-100001", "CLM-100013")));

        mvc.perform(get("/api/v1/claims").param("q", "schneider"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].claimNumber").value("CLM-100004"));

        mvc.perform(get("/api/v1/claims").param("size", "5").param("page", "1"))
                .andExpect(jsonPath("$.items", hasSize(5)))
                .andExpect(jsonPath("$.totalPages").value(4));
    }

    @Test
    void summaryCountsStatusesOverdueAndExposurePerCurrency() throws Exception {
        mvc.perform(get("/api/v1/claims/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByStatus.NEW").value(4))
                .andExpect(jsonPath("$.countsByStatus.IN_REVIEW").value(5))
                .andExpect(jsonPath("$.countsByStatus.AWAITING_INFO").value(3))
                .andExpect(jsonPath("$.countsByStatus.APPROVED").value(3))
                .andExpect(jsonPath("$.countsByStatus.REJECTED").value(2))
                .andExpect(jsonPath("$.countsByStatus.SETTLED").value(3))
                .andExpect(jsonPath("$.overdueCount").value(5))
                .andExpect(jsonPath("$.exposureByCurrency[*].currency", contains("AUD", "EUR", "GBP", "INR")))
                // GBP open claims: 3200 + 42000 + (8900 - 2500)
                .andExpect(jsonPath("$.exposureByCurrency[2].outstandingExposure").value(51600.00))
                .andExpect(jsonPath("$.markets", contains("AU", "DE", "FR", "GB", "IE", "IN")));
    }

    @Test
    void detailIncludesVersionAndAllowedTransitions() throws Exception {
        mvc.perform(get("/api/v1/claims/13"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimNumber").value("CLM-100013"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.allowedTransitions", contains("SETTLED", "IN_REVIEW")))
                .andExpect(jsonPath("$.outstandingExposure").value(6400.00))
                .andExpect(jsonPath("$.policy.currency").value("GBP"))
                .andExpect(jsonPath("$.claimant.fullName").value("Emily Hughes"));
    }

    @Test
    void settledClaimHasNoExposure() throws Exception {
        mvc.perform(get("/api/v1/claims/20"))
                .andExpect(jsonPath("$.outstandingExposure").value(0))
                .andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void unknownClaimIsNotFoundProblem() throws Exception {
        mvc.perform(get("/api/v1/claims/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void invalidParametersAreValidationProblems() throws Exception {
        mvc.perform(get("/api/v1/claims").param("status", "LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(get("/api/v1/claims").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
