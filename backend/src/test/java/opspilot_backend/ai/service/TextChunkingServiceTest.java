package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import opspilot_backend.ai.config.KnowledgeIngestionProperties;

class TextChunkingServiceTest {
    @Test void handlesShortAndEmptyInputs() {
        var service = new TextChunkingService(properties(10));
        assertEquals(1, service.splitIntoChunks("short runbook").size());
        assertThrows(IllegalArgumentException.class, () -> service.splitIntoChunks(" \n "));
        assertThrows(IllegalArgumentException.class, () -> service.splitIntoChunks(null));
    }

    @Test void preservesSizeAndOverlapAtHardBoundaries() {
        var service = new TextChunkingService(properties(10));
        String text = "x".repeat(2500);
        var chunks = service.splitIntoChunks(text);
        assertEquals(3, chunks.size());
        assertEquals(1000, chunks.get(0).length());
        assertEquals(chunks.get(0).substring(800), chunks.get(1).substring(0, 200));
        assertEquals(chunks.get(1).substring(800), chunks.get(2).substring(0, 200));
        assertTrue(chunks.stream().allMatch(chunk -> chunk.length() <= 1000));
    }

    @Test void enforcesMaximumChunkCount() {
        var service = new TextChunkingService(properties(2));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.splitIntoChunks("x".repeat(3000))).getMessage().contains("2 chunks"));
    }

    private static KnowledgeIngestionProperties properties(int maxChunks) {
        var properties = new KnowledgeIngestionProperties();
        properties.setMaxChunks(maxChunks);
        return properties;
    }
}
