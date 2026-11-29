
package opspilot_backend.auth.dto;

import java.time.OffsetDateTime;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String role,
        boolean enabled,
        OffsetDateTime createdAt
) {
}
