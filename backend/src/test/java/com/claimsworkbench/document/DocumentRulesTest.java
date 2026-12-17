package com.claimsworkbench.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DocumentRulesTest {

    @Test
    void detectsTypesFromContent() {
        assertThat(DocumentType.detect("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII))).contains(DocumentType.PDF);
        assertThat(DocumentType.detect(TestFiles.PNG_HEADER)).contains(DocumentType.PNG);
        assertThat(DocumentType.detect(TestFiles.JPEG_HEADER)).contains(DocumentType.JPEG);
    }

    @Test
    void rejectsOtherContent() {
        assertThat(DocumentType.detect("<html><script>".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(DocumentType.detect("PK\u0003\u0004".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
        assertThat(DocumentType.detect("%PD".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(DocumentType.detect(new byte[0])).isEmpty();
    }

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "../../test.pdf|test.pdf",
            "..\\..\\windows\\test.pdf|test.pdf",
            "/etc/passwd|passwd",
            "C:\\Users\\me\\photo.jpg|photo.jpg",
            "  report final.pdf  |report final.pdf",
            "..|document",
            "folder/|document",
            "''|document"})
    void cleansFileNames(String original, String expected) {
        assertThat(DocumentService.cleanFileName(original)).isEqualTo(expected);
    }

    @Test
    void removesControlCharactersAndLimitsLength() {
        assertThat(DocumentService.cleanFileName("bad\r\nname.pdf")).isEqualTo("badname.pdf");
        assertThat(DocumentService.cleanFileName(null)).isEqualTo("document");
        assertThat(DocumentService.cleanFileName("a".repeat(300) + ".pdf")).hasSize(255);
    }
}
