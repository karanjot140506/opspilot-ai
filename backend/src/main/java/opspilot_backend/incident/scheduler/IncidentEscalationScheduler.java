package opspilot_backend.incident.scheduler;

import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.incident.service.IncidentEscalationProcessor;
import opspilot_backend.common.logging.SafeLogThrowable;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.OffsetDateTime;
import java.time.Clock;

@Component
public class IncidentEscalationScheduler {

    private final IncidentRepository incidentRepository;
    private static final Logger log = LoggerFactory.getLogger(IncidentEscalationScheduler.class);
    private final IncidentEscalationProcessor processor;
    private final Clock clock;

    public IncidentEscalationScheduler(
            IncidentRepository incidentRepository,
            IncidentEscalationProcessor processor,
            Clock clock) {
        this.incidentRepository = incidentRepository;
        this.processor = processor;
        this.clock = clock;
    }

    @Scheduled(fixedRate = 60000)
    public void checkOverdueIncidents() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (Long incidentId : incidentRepository.findOverdueIncidentIds(now, now.minusMinutes(1))) {
            try {
                processor.processIncident(incidentId);
            } catch (RuntimeException ex) {
                log.error("Failed to process an overdue incident", SafeLogThrowable.from(ex));
            }
        }
    }
}
