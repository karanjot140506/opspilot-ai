
package opspilot_backend.auth.dto;

public record AuthResponse(
    String token,
    String tokenType,
    Long userId,
    String fullName,
    String email,
    String role
) {}
