
package opspilot_backend.ai.controller;

import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.service.KnowledgeIngestionService;
import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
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

    @PostMapping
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
        }
    }
}
