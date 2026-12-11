package opspilot_backend.incident.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import opspilot_backend.incident.activity.service.IncidentActivityService;
import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.notification.service.NotificationService;
import opspilot_backend.team.repository.TeamMemberRepository;

class IncidentServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    IncidentRepository incidents = mock(IncidentRepository.class);
    IncidentActivityService activities = mock(IncidentActivityService.class);
    TeamMemberRepository members = mock(TeamMemberRepository.class);
    NotificationService notifications = mock(NotificationService.class);
    IncidentService service;

    @BeforeEach void setup() { service = new IncidentService(incidents, activities, members, notifications, Clock.fixed(NOW.toInstant(), ZoneOffset.UTC)); }

    static Stream<Arguments> allowed() { return Stream.of(Arguments.of("OPEN","IN_PROGRESS"), Arguments.of("OPEN","RESOLVED"), Arguments.of("IN_PROGRESS","OPEN"), Arguments.of("IN_PROGRESS","RESOLVED"), Arguments.of("RESOLVED","OPEN")); }
    @ParameterizedTest @MethodSource("allowed") void allowsApprovedTransitions(String from, String to) {
        Incident i = incident(from); when(incidents.findById(1L)).thenReturn(Optional.of(i)); when(incidents.save(any())).thenAnswer(a -> a.getArgument(0));
        assertEquals(to, service.updateIncidentStatus(1L, to).getStatus());
        verify(activities).recordActivity(eq(1L), eq("STATUS_CHANGED"), anyString(), eq(from), eq(to));
    }

    static Stream<Arguments> rejected() { return Stream.of(Arguments.of("OPEN","CLOSED"), Arguments.of("IN_PROGRESS","CLOSED"), Arguments.of("RESOLVED","IN_PROGRESS")); }
    @ParameterizedTest @MethodSource("rejected") void rejectsUnsupportedTransitions(String from, String to) {
        Incident i = incident(from); when(incidents.findById(1L)).thenReturn(Optional.of(i));
        assertThrows(IllegalArgumentException.class, () -> service.updateIncidentStatus(1L, to)); verify(incidents, never()).save(any());
    }

    @Test void sameStatusIsNoOp() { Incident i=incident("OPEN"); when(incidents.findById(1L)).thenReturn(Optional.of(i)); assertSame(i, service.updateIncidentStatus(1L,"open")); verify(incidents, never()).save(any()); verifyNoInteractions(activities); }

    @Test void reopeningResetsResolutionCycleAndKeepsFirstResponseHistory() {
        Incident i=incident("RESOLVED"); i.setPriority("HIGH"); i.setFirstResponseAt(NOW.minusHours(9)); i.setResponseDueAt(NOW.minusHours(10)); i.setResolvedAt(NOW.minusHours(1)); i.setEscalationLevel(3); i.setEscalationExhausted(true);
        when(incidents.findById(1L)).thenReturn(Optional.of(i)); when(incidents.save(any())).thenAnswer(a->a.getArgument(0));
        Incident out=service.updateIncidentStatus(1L,"OPEN");
        assertNull(out.getResolvedAt()); assertEquals(NOW.plusHours(4),out.getResolutionDueAt()); assertEquals(NOW.minusHours(9),out.getFirstResponseAt()); assertEquals(NOW.minusHours(10),out.getResponseDueAt()); assertEquals(0,out.getEscalationLevel()); assertFalse(out.isEscalationExhausted());
    }

    @Test void priorityChangeDoesNotMoveDeadlinesAndResolvedMutationsFail() {
        Incident i=incident("OPEN"); OffsetDateTime response=i.getResponseDueAt(), resolution=i.getResolutionDueAt(); when(incidents.findById(1L)).thenReturn(Optional.of(i)); when(incidents.save(any())).thenAnswer(a->a.getArgument(0));
        service.updateIncidentPriority(1L,"CRITICAL"); assertEquals(response,i.getResponseDueAt()); assertEquals(resolution,i.getResolutionDueAt());
        i.setStatus("RESOLVED"); assertThrows(IllegalArgumentException.class,()->service.updateIncidentPriority(1L,"LOW")); assertThrows(IllegalArgumentException.class,()->service.assignIncident(1L,1L));
    }

    @Test void slaDeadlineIsBreachedAtExactBoundaryAndResolvedOnlyByStatus() {
        Incident i=incident("OPEN"); i.setResponseDueAt(NOW); i.setResolutionDueAt(NOW.plusHours(3)); assertEquals("BREACHED",service.getSlaStatus(i));
        i.setResolvedAt(NOW); i.setResponseDueAt(NOW.plusHours(5)); i.setResolutionDueAt(NOW.plusHours(5)); assertEquals("ON_TRACK",service.getSlaStatus(i));
        i.setStatus("RESOLVED"); assertEquals("COMPLETED",service.getSlaStatus(i));
    }

    @Test void slaReportsAtRiskAtThirtyMinuteBoundary() { Incident i=incident("OPEN"); i.setResponseDueAt(NOW.plusMinutes(30)); i.setResolutionDueAt(NOW.plusHours(2)); assertEquals("AT_RISK",service.getSlaStatus(i)); }

    @Test void resolutionDeadlineIsBreachedAtExactBoundary() { Incident i=incident("OPEN"); i.setFirstResponseAt(NOW.minusHours(1)); i.setResolutionDueAt(NOW); assertEquals("BREACHED",service.getSlaStatus(i)); }

    @Test void escalationProgressesAllStepsAndPersistsExhaustionOnlyOnce() {
        Incident i=incident("OPEN"); OffsetDateTime response=i.getResponseDueAt(), resolution=i.getResolutionDueAt(); when(incidents.save(any())).thenAnswer(a->a.getArgument(0));
        for (String expected : new String[]{"MEDIUM","HIGH","CRITICAL"}) { service.escalateIncident(i,NOW); assertEquals(expected,i.getPriority()); }
        assertEquals(response,i.getResponseDueAt()); assertEquals(resolution,i.getResolutionDueAt());
        assertTrue(i.isEscalationExhausted()); clearInvocations(activities,incidents);
        service.escalateIncident(i,NOW); assertTrue(i.isEscalationExhausted()); verify(incidents,never()).save(any()); verifyNoInteractions(activities);
    }

    @Test void alreadyCriticalIncidentIsMarkedExhaustedOnce() {
        Incident i=incident("OPEN"); i.setPriority("CRITICAL"); when(incidents.save(any())).thenAnswer(a->a.getArgument(0));
        service.escalateIncident(i,NOW); assertTrue(i.isEscalationExhausted()); verify(activities).recordActivity(eq(1L),eq("ESCALATION_EXHAUSTED"),anyString(),eq("CRITICAL"),eq("CRITICAL"));
        clearInvocations(incidents,activities); service.escalateIncident(i,NOW.plusMinutes(1)); verifyNoInteractions(incidents,activities);
    }

    @Test void resolvedIncidentCannotEscalate() { Incident i=incident("RESOLVED"); service.escalateIncident(i,NOW); verifyNoInteractions(incidents,activities,notifications); }

    @Test void optimisticLockConflictStopsActivityAndNotificationWrites() {
        Incident i=incident("OPEN"); i.setAssignedToId(5L);
        when(incidents.save(any())).thenThrow(new ObjectOptimisticLockingFailureException(Incident.class,1L));
        assertThrows(ObjectOptimisticLockingFailureException.class,()->service.escalateIncident(i,NOW));
        verifyNoInteractions(activities,notifications);
    }

    private Incident incident(String status) { Incident i=new Incident(); i.setId(1L); i.setStatus(status); i.setPriority("LOW"); i.setTitle("test"); i.setEscalationLevel(0); i.setResponseDueAt(NOW.plusHours(4)); i.setResolutionDueAt(NOW.plusHours(24)); return i; }
}
