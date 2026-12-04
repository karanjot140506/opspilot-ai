
package opspilot_backend.ai.controller;

import opspilot_backend.ai.service.KnowledgeSearchService;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeSearchController {

    private final KnowledgeSearchService searchService;

    public KnowledgeSearchController(
            KnowledgeSearchService searchService) {
        this.searchService = searchService;
    }

    @PostMapping("/search")
    public ResponseEntity<?> searchKnowledge(
            @RequestBody Map<String, Object> request) {

        try {
            String question = (String) request.get("question");

            int limit = request.get("limit") == null
                    ? 5
                    : Integer.parseInt(request.get("limit").toString());

            List<KnowledgeSearchResult> results =
                    searchService.search(question, limit);

            return ResponseEntity.ok(
                    Map.of(
                            "question", question,
                            "totalResults", results.size(),
                            "results", results
                    )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", exception.getMessage())
            );
        }
    }
}
