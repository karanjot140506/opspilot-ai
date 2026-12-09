
package opspilot_backend.incident.comment.service;

import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;
import opspilot_backend.incident.comment.dto.IncidentCommentResponse;
import opspilot_backend.incident.comment.entity.IncidentComment;
import opspilot_backend.incident.comment.repository.IncidentCommentRepository;
import opspilot_backend.incident.repository.IncidentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class IncidentCommentService {

    private final IncidentCommentRepository commentRepository;
    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;

    public IncidentCommentService(
            IncidentCommentRepository commentRepository,
            IncidentRepository incidentRepository,
            UserRepository userRepository) {

        this.commentRepository = commentRepository;
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public IncidentCommentResponse addComment(
            Long incidentId,
            String email,
            String content) {

        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("Comment cannot be empty.");
        }

        if (content.trim().length() > 5000) {
            throw new IllegalArgumentException(
                    "Comment cannot exceed 5000 characters.");
        }

        incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Incident not found: " + incidentId));

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        if (!user.isEnabled()) {
            throw new IllegalArgumentException(
                    "Disabled users cannot add comments.");
        }

        IncidentComment comment = new IncidentComment();
        comment.setIncidentId(incidentId);
        comment.setUserId(user.getId());
        comment.setContent(content.trim());

        IncidentComment saved = commentRepository.save(comment);

        return toResponse(saved, user);
    }

    @Transactional(readOnly = true)
    public List<IncidentCommentResponse> getComments(Long incidentId) {

        incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Incident not found: " + incidentId));

        return commentRepository
                .findByIncidentIdOrderByCreatedAtAsc(incidentId)
                .stream()
                .map(comment -> {
                    User user = userRepository.findById(comment.getUserId())
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Comment author not found."));

                    return toResponse(comment, user);
                })
                .toList();
    }

    private IncidentCommentResponse toResponse(
            IncidentComment comment,
            User user) {

        return new IncidentCommentResponse(
                comment.getId(),
                comment.getIncidentId(),
                comment.getUserId(),
                user.getFullName(),
                comment.getContent(),
                comment.getCreatedAt()
        );
    }
}
