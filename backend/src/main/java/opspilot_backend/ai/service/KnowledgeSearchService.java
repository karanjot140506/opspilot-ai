
package opspilot_backend.ai.service;

import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class KnowledgeSearchService {

    private static final double MIN_SIMILARITY = 0.60;

    private static final Set<String> STOP_WORDS = Set.of(
            "incident", "description", "severity", "priority",
            "service", "affected", "the", "and", "for", "with",
            "from", "this", "that", "what", "how", "can",
            "could", "would", "should", "into", "when",
            "where", "which", "have", "has", "was", "were",
            "are", "our", "your", "their", "will", "been",
            "test", "http", "error", "errors", "returning",
            "opspilot"
    );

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

        List<KnowledgeSearchResult> results =
                searchRepository.search(embedding, limit);

        Set<String> keywords = extractKeywords(question);

        return results.stream()
                .filter(result ->
                        result.similarity() != null
                        && result.similarity() >= MIN_SIMILARITY
                )
                .filter(result ->
                        hasKeywordRelevance(result.content(), keywords)
                )
                .collect(Collectors.toList());
    }

    private Set<String> extractKeywords(String text) {

        return Arrays.stream(
                text.toLowerCase(Locale.ROOT)
                        .split("[^a-z0-9]+")
        )
        .filter(word -> word.length() >= 4)
        .filter(word -> !STOP_WORDS.contains(word))
        .collect(Collectors.toSet());
    }

    private boolean hasKeywordRelevance(
            String content,
            Set<String> keywords) {

        if (content == null || content.isBlank()
                || keywords.isEmpty()) {
            return false;
        }

        Set<String> contentWords = extractKeywords(content);

        long matchingKeywords = keywords.stream()
                .filter(contentWords::contains)
                .count();

        return matchingKeywords >= 2;
    }
}
