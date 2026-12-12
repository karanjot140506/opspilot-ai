package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

class KnowledgeSearchServiceTest {
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private final KnowledgeSearchRepository repository = mock(KnowledgeSearchRepository.class);
    private final KnowledgeSearchService service = new KnowledgeSearchService(embeddings, repository);
    private final float[] queryEmbedding = new float[768];

    @BeforeEach
    void prepareEmbedding() {
        when(embeddings.generateEmbedding(anyString())).thenReturn(queryEmbedding);
    }

    @Test
    void returnsRelevantResultsAboveThreshold() {
        var relevant = result(1L, "Database connection timeout and recovery", 0.82);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(relevant));

        assertEquals(List.of(relevant), service.search("database connection", 5));
        verify(embeddings).generateEmbedding("database connection");
        verify(repository).search(queryEmbedding, 20);
    }

    @Test
    void returnsEmptyWhenRepositoryFindsNothing() {
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of());

        assertTrue(service.search("database connection", 5).isEmpty());
    }

    @Test
    void acceptsSimilarityExactlyAtThreshold() {
        var atThreshold = result(1L, "Database connection timeout", 0.60);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(atThreshold));

        assertEquals(List.of(atThreshold), service.search("database connection", 5));
    }

    @Test
    void rejectsSimilarityBelowThreshold() {
        when(repository.search(queryEmbedding, 20))
                .thenReturn(List.of(result(1L, "Database connection timeout", 0.5999)));

        assertTrue(service.search("database connection", 5).isEmpty());
    }

    @Test
    void oneKeywordQuestionCanPassWhenSemanticSimilarityIsSufficient() {
        var relevant = result(1L, "Database access and connection recovery", 0.95);
        when(repository.search(queryEmbedding, 20))
                .thenReturn(List.of(relevant));

        assertEquals(List.of(relevant), service.search("database", 5));
    }

    @Test
    void acronymQuestionCanPassWithoutKeywordTokenization() {
        var relevant = result(1L, "API gateway authentication configuration", 0.95);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(relevant));

        assertEquals(List.of(relevant), service.search("API", 5));
    }

    @Test
    void questionWithNoRetainedKeywordsStillUsesSemanticSimilarity() {
        var relevant = result(1L, "The service is available", 0.95);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(relevant));

        assertEquals(List.of(relevant), service.search("how can we", 5));
    }

    @Test
    void paraphrasedQuestionCanPassWhenExactKeywordOverlapIsInsufficient() {
        var relevant = result(1L, "Checkout transactions are declined by the payment processor", 0.91);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(relevant));

        assertEquals(List.of(relevant), service.search("Why is the payment gateway failing?", 5));
    }

    @Test
    void returnsMultipleChunksThatPassSemanticThreshold() {
        var first = result(1L, "Database connection timeout recovery", 0.90);
        var second = result(2L, "Database connection pool configuration", 0.75);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(first, second));

        assertEquals(List.of(first, second), service.search("database connection", 5));
    }

    @Test
    void rejectsSemanticallyIrrelevantResultsBelowTheExistingThreshold() {
        var irrelevant = result(1L, "Printer toner replacement instructions", 0.599);
        when(repository.search(queryEmbedding, 20)).thenReturn(List.of(irrelevant));

        assertTrue(service.search("database connection", 5).isEmpty());
    }

    @Test
    void overFetchesCandidatesThenAppliesThresholdAndFinalResultLimit() {
        var first = result(1L, "Database connection recovery", 0.94);
        var second = result(2L, "Database connection pool", 0.88);
        var third = result(3L, "Database connection timeout", 0.81);
        var belowThreshold = result(4L, "Unrelated content", 0.59);
        when(repository.search(queryEmbedding, 8))
                .thenReturn(List.of(first, second, third, belowThreshold));

        assertEquals(List.of(first, second), service.search("database connection", 2));
        verify(repository).search(queryEmbedding, 8);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void capsCandidateFetchAtEightyForMaximumRequestedResultCount() {
        when(repository.search(queryEmbedding, 80)).thenReturn(List.of());

        assertTrue(service.search("database connection", 20).isEmpty());

        verify(repository).search(queryEmbedding, 80);
    }

    private static KnowledgeSearchResult result(long id, String content, double similarity) {
        return new KnowledgeSearchResult(id, id, "Runbook " + id, 0, content, similarity);
    }
}
