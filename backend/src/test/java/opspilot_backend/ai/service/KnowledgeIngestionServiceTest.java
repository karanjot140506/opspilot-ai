package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;

class KnowledgeIngestionServiceTest {
    private final DocumentExtractionService extraction = mock(DocumentExtractionService.class);
    private final TextChunkingService chunking = mock(TextChunkingService.class);
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private final KnowledgeDocumentRepository documents = mock(KnowledgeDocumentRepository.class);
    private final KnowledgeDocumentPersistenceService persistence = mock(KnowledgeDocumentPersistenceService.class);
    private final KnowledgeIngestionService service = new KnowledgeIngestionService(extraction, chunking, embeddings, documents, persistence);
    private final MockMultipartFile file = new MockMultipartFile("file", "runbook.txt", "text/plain", "content".getBytes());

    @Test void aLaterChunkEmbeddingFailureNeverCallsPersistence() throws Exception {
        when(extraction.extractText(file)).thenReturn("content");
        when(chunking.splitIntoChunks("content")).thenReturn(List.of("chunk one", "chunk two"));
        when(embeddings.generateEmbedding("chunk one")).thenReturn(new float[768]);
        when(embeddings.generateEmbedding("chunk two")).thenThrow(new EmbeddingGenerationException("model unavailable"));

        assertThrows(EmbeddingGenerationException.class, () -> service.ingestDocument(file, 19L));
        verify(embeddings, times(2)).generateEmbedding(anyString());
        verifyNoInteractions(persistence, documents);
    }

    @Test void persistsOnlyAfterEveryChunkHasAnEmbedding() throws Exception {
        var expected = new KnowledgeDocument();
        expected.setStatus("COMPLETED");
        when(extraction.extractText(file)).thenReturn("content");
        when(chunking.splitIntoChunks("content")).thenReturn(List.of("chunk one", "chunk two"));
        float[] first = new float[768], second = new float[768];
        when(embeddings.generateEmbedding("chunk one")).thenReturn(first);
        when(embeddings.generateEmbedding("chunk two")).thenReturn(second);
        when(persistence.persistCompletedDocument(eq("runbook.txt"), eq("text/plain"), eq(19L), anyList(), anyList())).thenReturn(expected);

        assertSame(expected, service.ingestDocument(file, 19L));
        verify(persistence).persistCompletedDocument("runbook.txt", "text/plain", 19L,
                List.of("chunk one", "chunk two"), List.of(first, second));
    }
}
