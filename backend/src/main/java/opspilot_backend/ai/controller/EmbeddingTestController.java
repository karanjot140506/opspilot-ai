
package opspilot_backend.ai.controller;

import opspilot_backend.ai.service.EmbeddingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class EmbeddingTestController {

    private final EmbeddingService embeddingService;

    public EmbeddingTestController(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @PostMapping("/test-embedding")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> testEmbedding(@RequestBody Map<String, String> request) {

        String text = request.get("text");

        if (text == null || text.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Text cannot be empty"));
        }

        float[] embedding = embeddingService.generateEmbedding(text);

        return ResponseEntity.ok(Map.of(
                "inputText", text,
                "dimensions", embedding.length,
                "sampleVector", java.util.Arrays.copyOf(embedding, 5)
        ));
    }
}
