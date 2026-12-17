package com.claimsworkbench.message;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * The scheduler is off in tests (app.messages.scheduling-enabled=false), so each test runs the dispatcher
 * itself. The retry delay is zero in tests, so a failed message is due again at once.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MessageApiTest {

    static final int CLAIM = 6;       // CLM-100006
    static final int OTHER_CLAIM = 7; // CLM-100007

    @Autowired MockMvc mvc;
    @Autowired MessageDispatcher dispatcher;

    ResultActions queue(int claimId, String clientRequestId, String repairer, String body) throws Exception {
        return mvc.perform(post("/api/v1/claims/{id}/messages", claimId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"clientRequestId": "%s", "repairerName": "%s", "body": "%s"}"""
                        .formatted(clientRequestId, repairer, body)));
    }

    long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    ResultActions message(long id) throws Exception {
        // There is no single-message endpoint in DESIGN.md, so read it from the claim's list.
        return mvc.perform(get("/api/v1/claims/{id}/messages", CLAIM));
    }

    @Test
    void queuedAsPendingWith202ThenSent() throws Exception {
        long id = id(queue(CLAIM, "req-ok-1", "Smith Garage", "Please send a quote")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attempts").value(0))
                .andExpect(jsonPath("$.sentAt").doesNotExist()));

        dispatcher.dispatchDue();

        message(id)
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value("SENT"))
                .andExpect(jsonPath("$[0].attempts").value(1))
                .andExpect(jsonPath("$[0].sentAt").exists())
                .andExpect(jsonPath("$[0].nextAttemptAt").doesNotExist());
    }

    // ---- Duplicate clientRequestId ----

    @Test
    void repeatedClientRequestIdReturnsTheFirstMessage() throws Exception {
        long first = id(queue(CLAIM, "req-dup-1", "Smith Garage", "First text")
                .andExpect(status().isAccepted()));

        queue(CLAIM, "req-dup-1", "Smith Garage", "Second text")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(first))
                .andExpect(jsonPath("$.body").value("First text"));

        mvc.perform(get("/api/v1/claims/{id}/messages", CLAIM))
                .andExpect(jsonPath("$.length()").value(1));

        // One message, so one event.
        mvc.perform(get("/api/v1/claims/{id}/events", CLAIM))
                .andExpect(jsonPath("$[?(@.type == 'MESSAGE_QUEUED')]", hasSize(1)));
    }

    @Test
    void queueingAddsMessageQueuedEvent() throws Exception {
        queue(CLAIM, "req-event-1", "Smith Garage", "Please send a quote").andExpect(status().isAccepted());

        mvc.perform(get("/api/v1/claims/{id}/events", CLAIM))
                .andExpect(jsonPath("$[0].type").value("MESSAGE_QUEUED"))
                .andExpect(jsonPath("$[0].detail").value("To: Smith Garage"))
                .andExpect(jsonPath("$[0].actor").value("Jordan Lee"));
    }

    @Test
    void clientRequestIdUsedOnAnotherClaimIs400() throws Exception {
        queue(CLAIM, "req-dup-2", "Smith Garage", "Text").andExpect(status().isAccepted());

        queue(OTHER_CLAIM, "req-dup-2", "Smith Garage", "Text")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/claims/{id}/messages", OTHER_CLAIM))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/claims/{id}/events", OTHER_CLAIM))
                .andExpect(jsonPath("$[?(@.type == 'MESSAGE_QUEUED')]", hasSize(0)));
    }

    // ---- Retry limit ----

    @Test
    void threeFailedAttemptsThenFailedThenRetry() throws Exception {
        long id = id(queue(CLAIM, "req-fail-1", "FAIL Motors", "Please send a quote"));

        dispatcher.dispatchDue();
        message(id).andExpect(jsonPath("$[0].status").value("PENDING")).andExpect(jsonPath("$[0].attempts").value(1));
        dispatcher.dispatchDue();
        message(id).andExpect(jsonPath("$[0].status").value("PENDING")).andExpect(jsonPath("$[0].attempts").value(2));
        dispatcher.dispatchDue();
        message(id).andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].attempts").value(3))
                .andExpect(jsonPath("$[0].nextAttemptAt").doesNotExist());

        // No fourth attempt.
        dispatcher.dispatchDue();
        message(id).andExpect(jsonPath("$[0].status").value("FAILED")).andExpect(jsonPath("$[0].attempts").value(3));

        mvc.perform(post("/api/v1/messages/{id}/retry", id))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.attempts").value(0))
                .andExpect(jsonPath("$.nextAttemptAt").exists());

        // A second retry click while PENDING changes nothing.
        mvc.perform(post("/api/v1/messages/{id}/retry", id))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.attempts").value(0));

        dispatcher.dispatchDue();
        message(id).andExpect(jsonPath("$[0].status").value("PENDING")).andExpect(jsonPath("$[0].attempts").value(1));
    }

    @Test
    void sentMessageCannotBeRetried() throws Exception {
        long id = id(queue(CLAIM, "req-sent-1", "Smith Garage", "Text"));
        dispatcher.dispatchDue();

        mvc.perform(post("/api/v1/messages/{id}/retry", id))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
    }

    // ---- Validation and lookups ----

    @Test
    void missingFieldsAre400() throws Exception {
        mvc.perform(post("/api/v1/claims/{id}/messages", CLAIM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"repairerName\": \" \", \"body\": \"Text\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void unknownClaimOrMessageIs404() throws Exception {
        queue(9999, "req-404", "Smith Garage", "Text")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/claims/9999/messages"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/messages/9999/retry"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
