
package opspilot_backend.ai.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class DocumentExtractionService {

    public String extractText(MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        String fileName = file.getOriginalFilename();

        if (fileName == null) {
            throw new IllegalArgumentException("File name is missing");
        }

        String extension = fileName.substring(
                fileName.lastIndexOf('.') + 1
        ).toLowerCase(Locale.ROOT);

        String extractedText;

        if ("pdf".equals(extension)) {

            try (PDDocument document = Loader.loadPDF(file.getBytes())) {
                extractedText = new PDFTextStripper().getText(document);
            }

        } else if ("txt".equals(extension)) {

            extractedText = new String(
                    file.getBytes(),
                    StandardCharsets.UTF_8
            );

        } else {
            throw new IllegalArgumentException(
                    "Only PDF and TXT files are supported"
            );
        }

        if (extractedText.isBlank()) {
            throw new IllegalArgumentException(
                    "No readable text found in the uploaded document"
            );
        }

        return extractedText.trim();
    }
}

