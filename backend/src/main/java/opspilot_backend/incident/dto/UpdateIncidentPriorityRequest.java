package opspilot_backend.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateIncidentPriorityRequest(
        @NotBlank @Pattern(regexp = "(?i)\\s*(LOW|MEDIUM|HIGH|CRITICAL)\\s*") String priority) { }
