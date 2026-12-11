package opspilot_backend.incident.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignIncidentRequest(@NotNull @Positive Long teamMemberId) { }
