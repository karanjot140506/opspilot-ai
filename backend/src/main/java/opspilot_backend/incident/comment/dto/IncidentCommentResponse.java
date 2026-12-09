
package opspilot_backend.incident.comment.dto;

import java.time.OffsetDateTime;

public record IncidentCommentResponse(
        Long id,
        Long incidentId,
        Long userId,
        String authorName,
        String content,
        OffsetDateTime createdAt
) {
}

