
package opspilot_backend.ai.service;

import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class KnowledgeSearchService {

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

        return searchRepository.search(embedding, limit);
    }
}
