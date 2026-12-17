package com.claimsworkbench.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.claimsworkbench.document.DocumentService;
import com.claimsworkbench.document.DocumentStorage;
import com.claimsworkbench.document.TestFiles;
import com.claimsworkbench.message.MessageService;
import com.claimsworkbench.message.QueueMessageRequest;

/**
 * A document or message row and its timeline event are saved in one transaction: if the event cannot be
 * saved, the row is not saved either. Not @Transactional, so the services' own transactions really commit
 * or roll back.
 */
@SpringBootTest
class EventTransactionTest {

    static final long CLAIM = 2; // CLM-100002

    @MockitoBean ClaimEventRepository events;
    @Autowired DocumentService documentService;
    @Autowired MessageService messageService;
    @Autowired DocumentStorage storage;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void eventSaveFails() {
        when(events.save(any())).thenThrow(new DataAccessResourceFailureException("simulated event failure"));
    }

    @Test
    void documentRowIsRolledBackAndFileDeletedWhenEventFails() throws IOException {
        Set<Path> filesBefore = storedFiles();

        assertThatThrownBy(() -> documentService.upload(CLAIM, TestFiles.pdf("quote.pdf")))
                .isInstanceOf(DataAccessResourceFailureException.class);

        assertThat(count("document")).isZero();
        assertThat(storedFiles()).isEqualTo(filesBefore);
    }

    @Test
    void messageRowIsRolledBackWhenEventFails() {
        assertThatThrownBy(() -> messageService.queue(CLAIM,
                new QueueMessageRequest("req-rollback-1", "Smith Garage", "Text")))
                .isInstanceOf(DataAccessResourceFailureException.class);

        assertThat(count("repairer_message")).isZero();
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE claim_id = ?", Integer.class, CLAIM);
    }

    private Set<Path> storedFiles() throws IOException {
        try (Stream<Path> files = Files.list(storage.root())) {
            return files.collect(Collectors.toSet());
        }
    }
}
