package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

/**
 * Offline ranking metric checks. The JSON fixture stores expected relevant chunk
 * IDs and controlled repository candidates. The service is evaluated with mocked
 * embeddings and repository results, so no Ollama or external service is called.
 * Recall is averaged over answerable cases; precision@K and MRR are averaged over
 * all cases. Precision@K uses K as its denominator; unsupported cases contribute
 * zero to each metric.
 */
class KnowledgeRetrievalMetricsTest {
    private static final int K = 3;

    @Test
    void calculatesRecallPrecisionAndReciprocalRankForPartiallyRelevantResults() {
        Metrics metrics = calculate(List.of(90L, 20L, 10L), Set.of(10L, 20L, 30L), K);

        assertEquals(2.0 / 3.0, metrics.recallAtK(), 1.0e-9);
        assertEquals(2.0 / 3.0, metrics.precisionAtK(), 1.0e-9);
        assertEquals(0.5, metrics.reciprocalRank(), 1.0e-9);
    }

    @Test
    void emptyExpectedAndRetrievedSetsProduceZeroMetrics() {
        Metrics metrics = calculate(List.of(), Set.of(), K);

        assertEquals(new Metrics(0.0, 0.0, 0.0), metrics);
    }

    @Test
    void relevantSetWithNoRetrievedResultsHasZeroRecallPrecisionAndMrr() {
        Metrics metrics = calculate(List.of(), Set.of(1L, 2L), K);

        assertEquals(new Metrics(0.0, 0.0, 0.0), metrics);
    }

    @Test
    void documentedEvaluationFixtureHasExpectedCoverageAndAggregateMetrics() throws Exception {
        List<EvaluationCase> cases;
        try (InputStream input = getClass().getResourceAsStream("/rag/retrieval-evaluation.json")) {
            assertNotNull(input, "evaluation fixture must be on the test classpath");
            cases = new ObjectMapper().readValue(input, new TypeReference<>() {});
        }

        assertEquals(Set.of("exact terminology", "single keyword", "acronym", "paraphrase",
                "multiple documents", "irrelevant / unsupported"),
                cases.stream().map(EvaluationCase::category).collect(java.util.stream.Collectors.toSet()));
        assertTrue(cases.stream().anyMatch(item -> item.relevantDocumentIds().size() > 1));

        EmbeddingService embeddings = mock(EmbeddingService.class);
        KnowledgeSearchRepository repository = mock(KnowledgeSearchRepository.class);
        KnowledgeSearchService service = new KnowledgeSearchService(embeddings, repository);
        Map<String, float[]> questionVectors = new HashMap<>();
        Map<Float, List<KnowledgeSearchResult>> candidatesByVector = new HashMap<>();
        for (int index = 0; index < cases.size(); index++) {
            EvaluationCase item = cases.get(index);
            float[] vector = new float[EmbeddingService.REQUIRED_DIMENSIONS];
            vector[0] = index + 1;
            questionVectors.put(item.question(), vector);
            candidatesByVector.put(vector[0], item.fixtureCandidates().stream()
                    .map(candidate -> new KnowledgeSearchResult(candidate.chunkId(), candidate.documentId(),
                            candidate.title(), candidate.chunkIndex(), candidate.content(), candidate.similarity()))
                    .toList());
        }
        when(embeddings.generateEmbedding(anyString())).thenAnswer(invocation ->
                questionVectors.get(invocation.getArgument(0)));
        when(repository.search(any(float[].class), eq(K * 4))).thenAnswer(invocation -> {
            float[] queryVector = invocation.getArgument(0);
            return candidatesByVector.get(queryVector[0]);
        });

        double recallSum = 0.0;
        int answerableCases = 0;
        double precisionSum = 0.0;
        double reciprocalRankSum = 0.0;
        for (EvaluationCase item : cases) {
            Set<Long> relevant = new HashSet<>(item.expectedRelevantChunkIds());
            List<Long> retrievedChunkIds = service.search(item.question(), K).stream()
                    .map(KnowledgeSearchResult::chunkId).toList();
            Metrics metrics = calculate(retrievedChunkIds, relevant, K);
            if (!relevant.isEmpty()) {
                recallSum += metrics.recallAtK();
                answerableCases++;
            }
            precisionSum += metrics.precisionAtK();
            reciprocalRankSum += metrics.reciprocalRank();
        }

        assertEquals(1.0, recallSum / answerableCases, 1.0e-9);
        assertEquals(7.0 / 18.0, precisionSum / cases.size(), 1.0e-9);
        assertEquals(0.75, reciprocalRankSum / cases.size(), 1.0e-9);
        verify(repository, times(cases.size())).search(any(float[].class), eq(K * 4));
    }

    private static Metrics calculate(List<Long> rankedChunkIds, Set<Long> relevantChunkIds, int k) {
        assertTrue(k > 0);
        List<Long> topK = rankedChunkIds.stream().limit(k).toList();
        long relevantRetrieved = topK.stream().filter(relevantChunkIds::contains).count();
        double recall = relevantChunkIds.isEmpty() ? 0.0
                : (double) relevantRetrieved / relevantChunkIds.size();
        double precision = (double) relevantRetrieved / k;
        double reciprocalRank = 0.0;
        for (int index = 0; index < topK.size(); index++) {
            if (relevantChunkIds.contains(topK.get(index))) {
                reciprocalRank = 1.0 / (index + 1);
                break;
            }
        }
        return new Metrics(recall, precision, reciprocalRank);
    }

    private record Metrics(double recallAtK, double precisionAtK, double reciprocalRank) {}

    private record EvaluationCase(
            String id,
            String category,
            String question,
            List<String> relevantDocumentIds,
            List<Long> expectedRelevantChunkIds,
            List<EvaluationCandidate> fixtureCandidates) {}

    private record EvaluationCandidate(
            Long chunkId,
            Long documentId,
            String title,
            Integer chunkIndex,
            String content,
            Double similarity) {}
}
