package com.claimsworkbench.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.claimsworkbench.claim.ClaimQueryService;

/** Every API error is a ProblemDetail with a code, including errors Spring raises itself and unexpected ones. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ErrorCodesTest {

    @Autowired MockMvc mvc;
    @MockitoBean ClaimQueryService queries;

    @Test
    void unsupportedMethodIs405WithCode() throws Exception {
        mvc.perform(delete("/api/v1/claims/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void wrongContentTypeIs415WithCode() throws Exception {
        mvc.perform(post("/api/v1/claims/1/documents").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        mvc.perform(post("/api/v1/claims/1/status-transitions").contentType(MediaType.TEXT_PLAIN).content("IN_REVIEW"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void unexpectedErrorIs500WithGenericMessageAndIsLogged(CapturedOutput output) throws Exception {
        when(queries.summary()).thenThrow(new IllegalStateException("connection to db-host:5432 refused, user=sa"));

        mvc.perform(get("/api/v1/claims/summary"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.title").value("Unexpected error"))
                .andExpect(jsonPath("$.detail").value("Something went wrong on the server. Please try again later."))
                .andExpect(content().string(not(containsString("db-host"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));

        assertThat(output).contains("Unexpected error on GET /api/v1/claims/summary");
        assertThat(output).contains("java.lang.IllegalStateException: connection to db-host:5432 refused");
    }

    @Test
    void specificHandlersStillWinOverTheCatchAll() throws Exception {
        when(queries.detail(9999L)).thenThrow(new NotFoundException("Claim 9999 was not found."));

        mvc.perform(get("/api/v1/claims/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/claims").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
