package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import opspilot_backend.ai.config.KnowledgeIngestionProperties;

class DocumentExtractionServiceTest {
    @Test void extractsValidUtf8Text() throws Exception {
        var service = new DocumentExtractionService(properties());
        var file = textFile("ops.txt", "  runbook café  ".getBytes(StandardCharsets.UTF_8));
        assertEquals("runbook café", service.extractText(file));
    }

    @Test void rejectsNullEmptyAndBlankDocuments() {
        var service = new DocumentExtractionService(properties());
        assertThrows(IllegalArgumentException.class, () -> service.extractText(null));
        assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("empty.txt", new byte[0])));
        assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("blank.txt", "  \n".getBytes(StandardCharsets.UTF_8))));
    }

    @Test void rejectsUnsupportedAndCorruptFiles() {
        var service = new DocumentExtractionService(properties());
        assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("runbook.docx", new byte[]{1, 2, 3})));
        assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("broken.pdf", "not a pdf".getBytes(StandardCharsets.UTF_8))));
    }


    @Test void rejectsBinaryContentDisguisedAsTxt() {
        var service = new DocumentExtractionService(properties());
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(textFile("binary.txt", new byte[]{65, 0, 66})))
                .getMessage().contains("plain UTF-8 text"));
    }

    @Test void rejectsPdfContentDisguisedAsTxt() {
        var service = new DocumentExtractionService(properties());
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(textFile("document.txt", "%PDF-1.7".getBytes(StandardCharsets.UTF_8))))
                .getMessage().contains("PDF content"));
    }

    @Test void rejectsMalformedUtf8InsteadOfReplacingBytes() {
        var service = new DocumentExtractionService(properties());
        assertEquals("TXT files must contain valid UTF-8 text",
                assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("malformed.txt", new byte[]{(byte) 0xC3, 0x28}))).getMessage());
    }

    @Test void rejectsFilesOverTheBackendTenMegabyteLimit() {
        var service = new DocumentExtractionService(properties());
        var oversized = new MockMultipartFile("file", "large.txt", "text/plain", new byte[10 * 1024 * 1024 + 1]);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> service.extractText(oversized)).getMessage().contains("10 MB"));
    }

    @Test void rejectsExcessiveFilenameAndContentTypeLengths() {
        var service = new DocumentExtractionService(properties());
        assertThrows(IllegalArgumentException.class, () -> service.extractText(textFile("x".repeat(252) + ".txt", new byte[]{65})));
        var longMime = new MockMultipartFile("file", "ok.txt", "x".repeat(101), new byte[]{65});
        assertThrows(IllegalArgumentException.class, () -> service.extractText(longMime));
    }

    @Test void enforcesExtractedTextLimitWhileReadingTxt() {
        var service = new DocumentExtractionService(properties(100, 5, 10));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(textFile("long.txt", "123456".getBytes(StandardCharsets.UTF_8))))
                .getMessage().contains("5 characters"));
    }

    @Test void rejectsPdfOverPageLimitBeforeTextExtraction() throws Exception {
        var service = new DocumentExtractionService(properties(1, 100, 10));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(pdfFile("pages.pdf", blankPdf(2))))
                .getMessage().contains("page count"));
    }

    @Test void rejectsEncryptedPdf() throws Exception {
        var service = new DocumentExtractionService(properties());
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(pdfFile("encrypted.pdf", encryptedPdf())))
                .getMessage().contains("Encrypted PDF"));
    }

    @Test void rejectsPdfWhoseExtractedTextExceedsLimit() throws Exception {
        var service = new DocumentExtractionService(properties(10, 4, 10));
        byte[] pdf = pdfWithText("This text is too long");
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.extractText(pdfFile("long.pdf", pdf)))
                .getMessage().contains("4 characters"));
    }

    private static KnowledgeIngestionProperties properties() { return properties(250, 500_000, 750); }
    private static KnowledgeIngestionProperties properties(int pages, int chars, int chunks) {
        var properties = new KnowledgeIngestionProperties();
        properties.setMaxPdfPages(pages);
        properties.setMaxExtractedTextCharacters(chars);
        properties.setMaxChunks(chunks);
        return properties;
    }

    private static MockMultipartFile textFile(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "text/plain", bytes);
    }

    private static MockMultipartFile pdfFile(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/pdf", bytes);
    }

    private static byte[] blankPdf(int pages) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) document.addPage(new PDPage());
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] encryptedPdf() throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.protect(new StandardProtectionPolicy("owner", "user", new AccessPermission()));
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] pdfWithText(String text) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (var stream = new org.apache.pdfbox.pdmodel.PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                        org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                stream.showText(text);
                stream.endText();
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
