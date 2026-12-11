package opspilot_backend.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateIncidentStatusRequest(
        @NotBlank @Pattern(regexp = "(?i)\\s*(OPEN|IN_PROGRESS|RESOLVED)\\s*") String status) { }
