package com.claimsworkbench.message;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MessageController {

    private final MessageService messages;

    public MessageController(MessageService messages) {
        this.messages = messages;
    }

    @PostMapping("/claims/{claimId}/messages")
    public ResponseEntity<MessageView> queue(@PathVariable Long claimId,
                                             @Valid @RequestBody QueueMessageRequest request) {
        return ResponseEntity.accepted().body(messages.queue(claimId, request));
    }

    @GetMapping("/claims/{claimId}/messages")
    public List<MessageView> list(@PathVariable Long claimId) {
        return messages.list(claimId);
    }

    @PostMapping("/messages/{id}/retry")
    public ResponseEntity<MessageView> retry(@PathVariable Long id) {
        return ResponseEntity.accepted().body(messages.retry(id));
    }
}
