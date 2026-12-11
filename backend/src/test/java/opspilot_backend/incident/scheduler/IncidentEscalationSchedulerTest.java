package opspilot_backend.incident.scheduler;

import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.incident.service.IncidentEscalationProcessor;

class IncidentEscalationSchedulerTest {
    @Test void failureForOneIncidentDoesNotPreventFollowingIncidents() {
        IncidentRepository repository=mock(IncidentRepository.class); IncidentEscalationProcessor processor=mock(IncidentEscalationProcessor.class);
        when(repository.findOverdueIncidentIds(any(), any())).thenReturn(List.of(1L,2L,3L)); doThrow(new RuntimeException("simulated")).when(processor).processIncident(2L);
        new IncidentEscalationScheduler(repository,processor,Clock.systemUTC()).checkOverdueIncidents();
        verify(processor).processIncident(1L); verify(processor).processIncident(2L); verify(processor).processIncident(3L);
    }

    @Test void queriesAllEligibleOverdueLevelsAtCurrentTime() {
        IncidentRepository repository=mock(IncidentRepository.class); IncidentEscalationProcessor processor=mock(IncidentEscalationProcessor.class);
        when(repository.findOverdueIncidentIds(any(), any())).thenReturn(List.of());
        Clock clock=Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC);
        new IncidentEscalationScheduler(repository,processor,clock).checkOverdueIncidents();
        verify(repository).findOverdueIncidentIds(OffsetDateTime.now(clock), OffsetDateTime.now(clock).minusMinutes(1));
    }
}
