
package opspilot_backend.ai.controller;

import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.service.KnowledgeIngestionService;
import opspilot_backend.ai.service.EmbeddingGenerationException;
import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge/documents")
public class KnowledgeDocumentController {

    private final KnowledgeIngestionService ingestionService;
    private final UserRepository userRepository;

    public KnowledgeDocumentController(
            KnowledgeIngestionService ingestionService,
            UserRepository userRepository) {

        this.ingestionService = ingestionService;
        this.userRepository = userRepository;
    }

    // Upload a knowledge document
    @PostMapping
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        try {
            User user = userRepository
                    .findByEmail(authentication.getName())
                    .orElseThrow(() ->
                            new RuntimeException("Authenticated user not found"));

            KnowledgeDocument document =
                    ingestionService.ingestDocument(file, user.getId());

            return ResponseEntity.status(HttpStatus.CREATED).body(
                    Map.of(
                            "message", "Document uploaded and processed successfully",
                            "documentId", document.getId(),
                            "title", document.getTitle(),
                            "status", document.getStatus()
                    )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", exception.getMessage())
            );

        } catch (IOException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "Unable to read uploaded document")
            );

        } catch (EmbeddingGenerationException exception) {
            if (exception.isDependencyFailure()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                        Map.of("error", "Document embedding is temporarily unavailable; no document was stored.")
                );
            }
            throw exception;
        }
    }

    // Get all uploaded knowledge documents
    @GetMapping
    public ResponseEntity<List<KnowledgeDocument>> getAllDocuments() {

        List<KnowledgeDocument> documents =
                ingestionService.getAllDocuments();

        return ResponseEntity.ok(documents);
    }

    // Delete a document and its associated chunks and embeddings
    @DeleteMapping("/{documentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteDocument(
            @PathVariable Long documentId) {

        try {
            ingestionService.deleteDocument(documentId);

            return ResponseEntity.ok(
                    Map.of(
                            "message", "Knowledge document deleted successfully",
                            "documentId", documentId
                    )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", exception.getMessage())
            );
        }
    }
}
