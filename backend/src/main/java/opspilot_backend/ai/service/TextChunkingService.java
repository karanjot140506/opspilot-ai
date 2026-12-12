
package opspilot_backend.ai.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import opspilot_backend.ai.config.KnowledgeIngestionProperties;

@Service
public class TextChunkingService {

    private static final int CHUNK_SIZE = 1000;
    private static final int OVERLAP = 200;
    private final KnowledgeIngestionProperties properties;

    public TextChunkingService(KnowledgeIngestionProperties properties) {
        this.properties = properties;
    }

    public List<String> splitIntoChunks(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        List<String> chunks = new ArrayList<>();

        String cleanedText = text
                .replaceAll("\\s+", " ")
                .trim();

        int start = 0;

        while (start < cleanedText.length()) {

            int end = Math.min(
                    start + CHUNK_SIZE,
                    cleanedText.length()
            );

            if (end < cleanedText.length()) {

                int sentenceEnd = cleanedText.lastIndexOf(". ", end);

                if (sentenceEnd > start + CHUNK_SIZE / 2) {
                    end = sentenceEnd + 1;
                }
            }

            String chunk = cleanedText
                    .substring(start, end)
                    .trim();

            if (!chunk.isEmpty()) {
                if (chunks.size() >= properties.getMaxChunks()) {
                    throw new IllegalArgumentException(
                            "Document exceeds the configured limit of " + properties.getMaxChunks() + " chunks");
                }
                chunks.add(chunk);
            }

            if (end >= cleanedText.length()) {
                break;
            }

            start = Math.max(end - OVERLAP, start + 1);
        }

        return chunks;
    }
}
