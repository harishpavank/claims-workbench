package com.claimsworkbench.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/** Rows are rolled back after each test. Files stay under target/test-uploads. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DocumentApiTest {

    static final int OPEN_CLAIM = 1;      // CLM-100001, NEW
    static final int REJECTED_CLAIM = 16; // CLM-100016, REJECTED
    static final int TEN_MB = 10 * 1024 * 1024;

    @Autowired MockMvc mvc;
    @Autowired DocumentRepository documents;
    @Autowired DocumentStorage storage;

    ResultActions upload(int claimId, MockMultipartFile file) throws Exception {
        return mvc.perform(multipart("/api/v1/claims/{id}/documents", claimId).file(file));
    }

    long uploadedId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void uploadListAndDownload() throws Exception {
        byte[] bytes = TestFiles.pdfBytes(2048);
        ResultActions result = upload(OPEN_CLAIM, new MockMultipartFile("file", "repair-quote.pdf",
                "application/pdf", bytes))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/documents/")))
                .andExpect(jsonPath("$.claimId").value(OPEN_CLAIM))
                .andExpect(jsonPath("$.fileName").value("repair-quote.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.sizeBytes").value(2048))
                .andExpect(jsonPath("$.uploadedBy").value("Jordan Lee"))
                .andExpect(jsonPath("$.storageKey").doesNotExist());
        long id = uploadedId(result);

        mvc.perform(get("/api/v1/claims/{id}/documents", OPEN_CLAIM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));

        mvc.perform(get("/api/v1/documents/{id}/content", id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("repair-quote.pdf")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(bytes));
    }

    // ---- Timeline ----

    @Test
    void uploadAddsDocumentAddedEvent() throws Exception {
        upload(OPEN_CLAIM, TestFiles.pdf("../../repair-quote.pdf")).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/claims/{id}/events", OPEN_CLAIM))
                .andExpect(jsonPath("$[0].type").value("DOCUMENT_ADDED"))
                .andExpect(jsonPath("$[0].detail").value("File: repair-quote.pdf"))
                .andExpect(jsonPath("$[0].actor").value("Jordan Lee"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void refusedUploadsAddNoEvent() throws Exception {
        upload(OPEN_CLAIM, new MockMultipartFile("file", "big.pdf", "application/pdf",
                TestFiles.pdfBytes(TEN_MB + 1))).andExpect(status().isContentTooLarge());
        upload(OPEN_CLAIM, new MockMultipartFile("file", "fake.pdf", "application/pdf",
                "not a pdf".getBytes(StandardCharsets.US_ASCII))).andExpect(status().isUnsupportedMediaType());

        mvc.perform(get("/api/v1/claims/{id}/events", OPEN_CLAIM))
                .andExpect(jsonPath("$[?(@.type == 'DOCUMENT_ADDED')]", hasSize(0)));
    }

    // ---- File names ----

    @Test
    void pathInFileNameIsIgnored() throws Exception {
        long before = countFilesNear();
        long id = uploadedId(upload(OPEN_CLAIM, TestFiles.pdf("../../test.pdf"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("test.pdf")));

        Document saved = documents.findById(id).orElseThrow();
        assertThat(saved.getStorageKey()).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        Path stored = storage.root().resolve(saved.getStorageKey());
        assertThat(stored).isRegularFile();
        assertThat(stored.getParent()).isEqualTo(storage.root());

        // Nothing was written where the name pointed.
        assertThat(storage.root().resolve("../../test.pdf").normalize()).doesNotExist();
        assertThat(storage.root().resolve("../test.pdf").normalize()).doesNotExist();
        assertThat(countFilesNear()).isEqualTo(before);

        mvc.perform(get("/api/v1/documents/{id}/content", id))
                .andExpect(header().string("Content-Disposition", containsString("filename=\"test.pdf\"")));
    }

    // ---- Size limit ----

    @Test
    void fileOfExactlyTenMegabytesIsAccepted() throws Exception {
        upload(OPEN_CLAIM, new MockMultipartFile("file", "big.pdf", "application/pdf", TestFiles.pdfBytes(TEN_MB)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sizeBytes").value(TEN_MB));
    }

    @Test
    void fileOverTenMegabytesIs413AndNotStored() throws Exception {
        long before = countStoredFiles();
        upload(OPEN_CLAIM, new MockMultipartFile("file", "big.pdf", "application/pdf",
                TestFiles.pdfBytes(TEN_MB + 1)))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
        assertThat(countStoredFiles()).isEqualTo(before);
        assertThat(documents.findByClaimIdOrderByUploadedAtDescIdDesc((long) OPEN_CLAIM)).isEmpty();
    }

    // ---- Type checks ----

    @Test
    void pngAndJpegAreAccepted() throws Exception {
        upload(OPEN_CLAIM, new MockMultipartFile("file", "damage.png", "image/png", TestFiles.PNG_HEADER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"));
        upload(OPEN_CLAIM, new MockMultipartFile("file", "damage.jpg", "image/jpeg", TestFiles.JPEG_HEADER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"));
    }

    @Test
    void fileNamedPdfWithOtherContentIs415() throws Exception {
        long before = countStoredFiles();
        upload(OPEN_CLAIM, new MockMultipartFile("file", "invoice.pdf", "application/pdf",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

        upload(OPEN_CLAIM, new MockMultipartFile("file", "photo.png", "image/png",
                "MZ executable".getBytes(StandardCharsets.US_ASCII)))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
        assertThat(countStoredFiles()).isEqualTo(before);
    }

    @Test
    void storedTypeComesFromContentNotDeclaredType() throws Exception {
        upload(OPEN_CLAIM, new MockMultipartFile("file", "scan.png", "image/png", TestFiles.pdfBytes(64)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/pdf"));
    }

    @Test
    void emptyOrMissingFileIs400() throws Exception {
        upload(OPEN_CLAIM, new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        upload(OPEN_CLAIM, new MockMultipartFile("other", "x.pdf", "application/pdf", TestFiles.pdfBytes(64)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ---- Claims and lookups ----

    @Test
    void uploadWorksOnRejectedClaim() throws Exception {
        upload(REJECTED_CLAIM, TestFiles.pdf("appeal-evidence.pdf"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claimId").value(REJECTED_CLAIM));
    }

    @Test
    void unknownClaimOrDocumentIs404() throws Exception {
        long before = countStoredFiles();
        upload(9999, TestFiles.pdf("x.pdf"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        assertThat(countStoredFiles()).isEqualTo(before);

        mvc.perform(get("/api/v1/claims/9999/documents"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/documents/9999/content"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private long countStoredFiles() throws IOException {
        try (Stream<Path> files = Files.list(storage.root())) {
            return files.count();
        }
    }

    /** Files named test.pdf anywhere from two levels above storage down. */
    private long countFilesNear() throws IOException {
        Path top = storage.root().getParent().getParent();
        try (Stream<Path> files = Files.walk(top, 3)) {
            return files.filter(p -> p.getFileName().toString().equals("test.pdf")).count();
        }
    }
}
