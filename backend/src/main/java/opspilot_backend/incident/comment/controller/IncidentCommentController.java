
package opspilot_backend.incident.comment.controller;

import opspilot_backend.incident.comment.dto.AddIncidentCommentRequest;
import opspilot_backend.incident.comment.dto.IncidentCommentResponse;
import opspilot_backend.incident.comment.service.IncidentCommentService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/incidents/{incidentId}/comments")
public class IncidentCommentController {

    private final IncidentCommentService commentService;

    public IncidentCommentController(
            IncidentCommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<IncidentCommentResponse> addComment(
            @PathVariable Long incidentId,
            @RequestBody AddIncidentCommentRequest request,
            Authentication authentication) {

        IncidentCommentResponse response = commentService.addComment(
                incidentId,
                authentication.getName(),
                request.content()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<IncidentCommentResponse>> getComments(
            @PathVariable Long incidentId) {

        return ResponseEntity.ok(
                commentService.getComments(incidentId)
        );
    }
}

