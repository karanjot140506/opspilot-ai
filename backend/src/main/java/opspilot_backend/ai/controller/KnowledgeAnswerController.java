
package opspilot_backend.ai.controller;

import opspilot_backend.ai.service.KnowledgeAnswerService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeAnswerController {

    private final KnowledgeAnswerService answerService;

    public KnowledgeAnswerController(
            KnowledgeAnswerService answerService) {
        this.answerService = answerService;
    }

    @PostMapping("/ask")
    public ResponseEntity<?> askQuestion(
            @RequestBody Map<String, String> request) {

        try {
            String question = request.get("question");

            if (question == null || question.isBlank()) {
                return ResponseEntity.badRequest().body(
                        Map.of("error", "Question cannot be empty")
                );
            }

            String answer = answerService.askQuestion(question);

            return ResponseEntity.ok(
                    Map.of(
                            "question", question,
                            "answer", answer
                    )
            );

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", exception.getMessage())
            );
        }
    }
}
