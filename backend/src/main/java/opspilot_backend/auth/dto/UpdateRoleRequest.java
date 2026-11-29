
package opspilot_backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateRoleRequest(

        @NotBlank(message = "Role is required")
        @Pattern(
                regexp = "ADMIN|MANAGER|ENGINEER",
                message = "Role must be ADMIN, MANAGER, or ENGINEER"
        )
        String role

) {
}

