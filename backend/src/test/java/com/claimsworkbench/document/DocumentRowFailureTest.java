package com.claimsworkbench.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** If the row cannot be saved, the file already written is deleted (DESIGN.md section 6). */
@SpringBootTest
class DocumentRowFailureTest {

    @MockitoBean DocumentRepository documents;
    @Autowired DocumentService service;
    @MockitoSpyBean DocumentStorage storage;

    @Test
    void fileIsDeletedWhenRowFails() throws IOException {
        when(documents.save(any())).thenThrow(new DataIntegrityViolationException("simulated row failure"));
        Set<Path> before = storedFiles();

        assertThatThrownBy(() -> service.upload(1L, TestFiles.pdf("quote.pdf")))
                .isInstanceOf(DataIntegrityViolationException.class);

        // A file was written, then deleted when the row failed.
        ArgumentCaptor<String> deleted = ArgumentCaptor.forClass(String.class);
        verify(storage).store(any());
        verify(storage).delete(deleted.capture());
        assertThat(deleted.getValue()).isNotBlank();
        assertThat(storage.root().resolve(deleted.getValue())).doesNotExist();
        assertThat(storedFiles()).isEqualTo(before);
    }

    private Set<Path> storedFiles() throws IOException {
        try (Stream<Path> files = Files.list(storage.root())) {
            return files.collect(Collectors.toSet());
        }
    }
}
