package opspilot_backend.incident.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;

@Service
public class IncidentEscalationProcessor {
    private final IncidentRepository incidentRepository;
    private final IncidentService incidentService;
    private final Clock clock;

    public IncidentEscalationProcessor(IncidentRepository incidentRepository, IncidentService incidentService, Clock clock) {
        this.incidentRepository = incidentRepository;
        this.incidentService = incidentService;
        this.clock = clock;
    }

    @Transactional
    public void processIncident(Long id) {
        Incident incident = incidentRepository.findByIdForUpdate(id).orElse(null);
        if (incident == null || "RESOLVED".equals(incident.getStatus()) || incident.isEscalationExhausted()
                || incident.getResolutionDueAt() == null || incident.getResolutionDueAt().isAfter(OffsetDateTime.now(clock))) return;
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (incident.getEscalationLastAt() != null && incident.getEscalationLastAt().isAfter(now.minusMinutes(1))) return;
        incidentService.escalateIncident(incident, now);
    }
}
