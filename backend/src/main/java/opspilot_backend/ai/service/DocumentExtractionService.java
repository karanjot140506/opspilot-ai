
package opspilot_backend.ai.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import opspilot_backend.ai.config.KnowledgeIngestionProperties;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class DocumentExtractionService {
    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
    private static final int READ_BUFFER_SIZE = 8192;

    private final KnowledgeIngestionProperties properties;

    public DocumentExtractionService(KnowledgeIngestionProperties properties) {
        this.properties = properties;
    }

    public String extractText(MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        String fileName = file.getOriginalFilename();

        if (fileName == null) {
            throw new IllegalArgumentException("File name is missing");
        }
        if (fileName.isBlank()) {
            throw new IllegalArgumentException("File name cannot be blank");
        }
        if (fileName.length() > 255) {
            throw new IllegalArgumentException("File name must be 255 characters or fewer");
        }
        String contentType = file.getContentType();
        if (contentType != null && contentType.length() > 100) {
            throw new IllegalArgumentException("Content type must be 100 characters or fewer");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("File size must be 10 MB or smaller");
        }

        String extension = fileName.substring(
                fileName.lastIndexOf('.') + 1
        ).toLowerCase(Locale.ROOT);

        if (!"pdf".equals(extension) && !"txt".equals(extension)) {
            throw new IllegalArgumentException(
                    "Only PDF and TXT files are supported"
            );
        }

        validateFileContent(file, extension);

        String extractedText;
        try {
            extractedText = "pdf".equals(extension)
                    ? extractPdf(file)
                    : extractTxt(file);
        } catch (TextLimitExceededException exception) {
            throw textLimitException(exception);
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("TXT files must contain valid UTF-8 text", exception);
        } catch (IOException exception) {
            throw new IllegalArgumentException("The uploaded document is corrupt or could not be read", exception);
        }

        if (extractedText.isBlank()) {
            throw new IllegalArgumentException(
                    "No readable text found in the uploaded document"
            );
        }

        return extractedText.trim();
    }


    private void validateFileContent(MultipartFile file, String extension) throws IOException {
        try (InputStream input = file.getInputStream()) {
            byte[] prefix = input.readNBytes(5);
            boolean isPdf = prefix.length == 5
                    && prefix[0] == '%'
                    && prefix[1] == 'P'
                    && prefix[2] == 'D'
                    && prefix[3] == 'F'
                    && prefix[4] == '-';

            if ("pdf".equals(extension) && !isPdf) {
                throw new IllegalArgumentException("PDF files must contain a valid PDF signature");
            }
            if ("txt".equals(extension)) {
                if (isPdf) {
                    throw new IllegalArgumentException("PDF content cannot be uploaded with a TXT extension");
                }
                for (byte value : prefix) {
                    if (value == 0) {
                        throw new IllegalArgumentException("TXT files must contain plain UTF-8 text");
                    }
                }
                int value;
                while ((value = input.read()) != -1) {
                    if (value == 0) {
                        throw new IllegalArgumentException("TXT files must contain plain UTF-8 text");
                    }
                }
            }
        }
    }

    private String extractPdf(MultipartFile file) throws IOException {
        try (InputStream input = file.getInputStream();
                RandomAccessReadBuffer randomAccess = new RandomAccessReadBuffer(input);
                PDDocument document = Loader.loadPDF(randomAccess, IOUtils.createTempFileOnlyStreamCache())) {
            if (document.isEncrypted()) {
                throw new IllegalArgumentException("Encrypted PDF files are not supported");
            }
            if (document.getNumberOfPages() > properties.getMaxPdfPages()) {
                throw new IllegalArgumentException("PDF page count exceeds the configured limit of " + properties.getMaxPdfPages());
            }

            BoundedStringWriter output = new BoundedStringWriter(properties.getMaxExtractedTextCharacters());
            new PDFTextStripper().writeText(document, output);
            return output.toString();
        } catch (IllegalArgumentException | TextLimitExceededException exception) {
            throw exception;
        } catch (InvalidPasswordException exception) {
            throw new IllegalArgumentException("Encrypted PDF files are not supported", exception);
        } catch (IOException exception) {
            throw exception;
        }
    }

    private String extractTxt(MultipartFile file) throws IOException {
        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[READ_BUFFER_SIZE];
        try (InputStream input = file.getInputStream(); Reader reader = new InputStreamReader(input, decoder)) {
            int count;
            while ((count = reader.read(buffer)) != -1) {
                if (text.length() + count > properties.getMaxExtractedTextCharacters()) {
                    throw new TextLimitExceededException();
                }
                text.append(buffer, 0, count);
            }
        }
        return text.toString();
    }

    private IllegalArgumentException textLimitException(Throwable cause) {
        return new IllegalArgumentException(
                "Extracted text exceeds the configured limit of " + properties.getMaxExtractedTextCharacters() + " characters", cause);
    }

    private static final class TextLimitExceededException extends IOException {
    }

    private static final class BoundedStringWriter extends Writer {
        private final int maximumCharacters;
        private final StringBuilder value = new StringBuilder();

        private BoundedStringWriter(int maximumCharacters) {
            this.maximumCharacters = maximumCharacters;
        }

        @Override
        public void write(char[] characters, int offset, int length) throws IOException {
            if (value.length() + length > maximumCharacters) {
                throw new TextLimitExceededException();
            }
            value.append(characters, offset, length);
        }

        @Override public void flush() { }
        @Override public void close() { }
        @Override public String toString() { return value.toString(); }
    }
}

