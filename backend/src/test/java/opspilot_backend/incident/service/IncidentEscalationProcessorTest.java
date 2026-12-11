package opspilot_backend.incident.service;

import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;

class IncidentEscalationProcessorTest {
    private final IncidentRepository repo=mock(IncidentRepository.class);
    private final IncidentService service=mock(IncidentService.class);
    private final Clock clock=Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final IncidentEscalationProcessor processor=new IncidentEscalationProcessor(repo,service,clock);

    @Test void escalatesAtExactDeadlineUnderLockedRead() {
        Incident i=new Incident(); i.setId(8L); i.setStatus("OPEN"); i.setResolutionDueAt(OffsetDateTime.now(clock)); when(repo.findByIdForUpdate(8L)).thenReturn(Optional.of(i));
        processor.processIncident(8L); verify(service).escalateIncident(i,OffsetDateTime.now(clock));
    }
    @Test void skipsResolvedExhaustedAndNotYetDueRows() {
        Incident i=new Incident(); i.setStatus("RESOLVED"); when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(i)); processor.processIncident(1L);
        i.setStatus("OPEN"); i.setEscalationExhausted(true); processor.processIncident(1L);
        i.setEscalationExhausted(false); i.setResolutionDueAt(OffsetDateTime.now(clock).plusNanos(1)); processor.processIncident(1L);
        verifyNoInteractions(service);
    }
    @Test void missingIncidentIsIgnored() { when(repo.findByIdForUpdate(4L)).thenReturn(Optional.empty()); processor.processIncident(4L); verifyNoInteractions(service); }
    @Test void aSecondCommittedProcessingPassCannotCreateDuplicateEscalation() {
        Incident i=new Incident(); i.setId(3L); i.setStatus("OPEN"); i.setResolutionDueAt(OffsetDateTime.now(clock));
        when(repo.findByIdForUpdate(3L)).thenReturn(Optional.of(i));
        doAnswer(inv -> { i.setEscalationLastAt(inv.getArgument(1)); return null; }).when(service).escalateIncident(eq(i),any());
        processor.processIncident(3L); processor.processIncident(3L); verify(service,times(1)).escalateIncident(eq(i),any());
    }
    private Incident exhausted() { Incident i=new Incident(); i.setStatus("OPEN"); i.setEscalationExhausted(true); i.setResolutionDueAt(OffsetDateTime.now(clock)); return i; }
}
