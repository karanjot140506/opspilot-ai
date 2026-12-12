
package opspilot_backend.ai.service;

import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KnowledgeSearchService {

    private static final double MIN_SIMILARITY = 0.60;
    private static final int CANDIDATE_POOL_MULTIPLIER = 4;
    private static final int MAX_CANDIDATES = 80;

    private final EmbeddingService embeddingService;
    private final KnowledgeSearchRepository searchRepository;

    public KnowledgeSearchService(
            EmbeddingService embeddingService,
            KnowledgeSearchRepository searchRepository) {

        this.embeddingService = embeddingService;
        this.searchRepository = searchRepository;
    }

    public List<KnowledgeSearchResult> search(
            String question,
            int limit) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Search question cannot be empty"
            );
        }

        if (limit < 1 || limit > 20) {
            throw new IllegalArgumentException(
                    "Search limit must be between 1 and 20"
            );
        }

        float[] embedding =
                embeddingService.generateEmbedding(question);

        // Fetch a bounded candidate pool before applying the semantic threshold,
        // then cap the final response at the caller's requested limit.
        int candidateLimit = Math.min(
                limit * CANDIDATE_POOL_MULTIPLIER,
                MAX_CANDIDATES
        );
        List<KnowledgeSearchResult> candidates =
                searchRepository.search(embedding, candidateLimit);

        // Similarity remains the relevance signal. A hard lexical gate caused
        // false negatives for acronyms, single-term queries, and paraphrases.
        return candidates.stream()
                .filter(result ->
                        result.similarity() != null
                        && result.similarity() >= MIN_SIMILARITY
                )
                .limit(limit)
                .toList();
    }
}
