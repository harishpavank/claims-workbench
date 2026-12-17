package com.claimsworkbench.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** clientRequestId is made once by the client per message, so a repeated send returns the first message. */
public record QueueMessageRequest(
        @NotBlank @Size(max = 100) String clientRequestId,
        @NotBlank @Size(max = 200) String repairerName,
        @NotBlank @Size(max = 4000) String body) {
}
