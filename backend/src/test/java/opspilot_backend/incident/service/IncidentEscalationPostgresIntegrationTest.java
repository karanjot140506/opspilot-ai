package opspilot_backend.incident.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;
import opspilot_backend.incident.activity.entity.IncidentActivity;
import opspilot_backend.incident.activity.repository.IncidentActivityRepository;
import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.incident.scheduler.IncidentEscalationScheduler;
import opspilot_backend.notification.entity.Notification;
import opspilot_backend.notification.repository.NotificationRepository;
import opspilot_backend.team.entity.TeamMember;
import opspilot_backend.team.repository.TeamMemberRepository;

@SpringBootTest
class IncidentEscalationPostgresIntegrationTest {
    private static final long LOCK_WAIT_TIMEOUT_SECONDS = 15;

    @Autowired private DataSource dataSource;
    @PersistenceContext private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private IncidentRepository incidents;
    @Autowired private IncidentActivityRepository activities;
    @Autowired private NotificationRepository notifications;
    @Autowired private TeamMemberRepository teamMembers;
    @Autowired private UserRepository users;
    @Autowired private IncidentEscalationProcessor processor;
    @Autowired private IncidentEscalationScheduler scheduler;
    @MockitoSpyBean private IncidentService incidentService;

    private final Set<Long> incidentIds = ConcurrentHashMap.newKeySet();
    private final Set<Long> teamMemberIds = ConcurrentHashMap.newKeySet();
    private final Set<Long> userIds = ConcurrentHashMap.newKeySet();
    private TransactionTemplate tx;

    @BeforeEach
    void clearIds() {
        incidentIds.clear();
        teamMemberIds.clear();
        userIds.clear();
        tx = new TransactionTemplate(transactionManager);
    }

    @AfterEach
    void removeFixtureRows() {
        incidentIds.forEach(id -> jdbc.update("delete from incidents where id = ?", id));
        teamMemberIds.forEach(id -> jdbc.update("delete from team_members where id = ?", id));
        userIds.forEach(id -> jdbc.update("delete from users where id = ?", id));
    }

    @Test
    void flywayAppliedV13AndHibernateValidatedTheMappedSchema() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertEquals("PostgreSQL", connection.getMetaData().getDatabaseProductName());
        }
        assertNotNull(flyway.info().current());
        assertEquals("13", flyway.info().current().getVersion().toString());
        assertEquals(3, jdbc.queryForObject("""
                select count(*) from information_schema.columns
                where table_schema = current_schema() and table_name = 'incidents'
                  and column_name in ('version', 'escalation_exhausted', 'escalation_last_at')
                """, Integer.class));
        // The Spring context could only start with spring.jpa.hibernate.ddl-auto=validate satisfied.
    }

    @Test
    void twoConcurrentProcessorsSerializeAndCommitOnlyOneEscalationInTheInterval() throws Exception {
        long id = createOverdueIncident(true);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch firstHasProcessed = new CountDownLatch(1);
        CountDownLatch releaseFirstTransaction = new CountDownLatch(1);
        CountDownLatch secondIsAboutToProcess = new CountDownLatch(1);
        AtomicInteger firstPid = new AtomicInteger();
        AtomicInteger secondPid = new AtomicInteger();

        try {
            Future<?> first = workers.submit(() -> tx.executeWithoutResult(status -> {
                firstPid.set(currentPostgresPid());
                processor.processIncident(id);
                firstHasProcessed.countDown();
                await(releaseFirstTransaction);
            }));
            assertTrue(firstHasProcessed.await(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS));

            Future<?> second = workers.submit(() -> {
                assertTrue(firstHasProcessed.getCount() == 0);
                tx.executeWithoutResult(status -> {
                    secondPid.set(currentPostgresPid());
                    secondIsAboutToProcess.countDown();
                    processor.processIncident(id);
                });
            });
            assertTrue(secondIsAboutToProcess.await(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            assertNotEquals(firstPid.get(), secondPid.get(), "the workers must use separate PostgreSQL sessions");
            awaitDatabaseLockWait(secondPid.get(), firstPid.get());

            releaseFirstTransaction.countDown();
            first.get(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            second.get(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } finally {
            releaseFirstTransaction.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        }

        Incident result = incidents.findById(id).orElseThrow();
        assertEquals("MEDIUM", result.getPriority());
        assertEquals(1, result.getEscalationLevel());
        assertFalse(result.isEscalationExhausted());
        assertNotNull(result.getEscalationLastAt());
        assertEquals(1, activityCount(id, "ESCALATED"));
        assertEquals(1, notificationCount(id, "ESCALATED"));
    }

    @Test
    void realPostgresConstraintFailureRollsBackIncidentActivityAndNotificationWrites() {
        long id = createOverdueIncident(true);

        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(status -> {
            processor.processIncident(id);
            entityManager.flush();
            // A real immediate PostgreSQL FK violation, after the processor's writes have run in this transaction.
            jdbc.update("""
                    insert into notifications
                        (incident_id, recipient_team_member_id, recipient_user_id, type, title, message, is_read, created_at)
                    values (?, ?, ?, 'TEST', 'forced failure', 'forced failure', false, now())
                    """, id, Long.MAX_VALUE, userIds.stream().findFirst().orElseThrow());
        }));

        Incident unchanged = incidents.findById(id).orElseThrow();
        assertEquals("LOW", unchanged.getPriority());
        assertEquals(0, unchanged.getEscalationLevel());
        assertFalse(unchanged.isEscalationExhausted());
        assertNull(unchanged.getEscalationLastAt());
        assertEquals(0, activityCount(id, "ESCALATED"));
        assertEquals(0, notificationCount(id, "ESCALATED"));
    }

    @Test
    void staleEntityUpdateRollsBackItsActivityAndNotificationWrites() {
        long id = createOverdueIncident(true);
        Incident stale = incidents.findById(id).orElseThrow();
        Long staleVersion = stale.getVersion();

        tx.executeWithoutResult(status -> {
            Incident current = incidents.findById(id).orElseThrow();
            current.setPriority("HIGH");
            incidents.saveAndFlush(current);
        });
        Incident current = incidents.findById(id).orElseThrow();
        assertTrue(current.getVersion() > staleVersion);

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> tx.executeWithoutResult(status -> {
            IncidentActivity activity = new IncidentActivity();
            activity.setIncidentId(id);
            activity.setAction("STALE_WRITE");
            activity.setDescription("must roll back");
            activity.setOldValue("LOW");
            activity.setNewValue("CRITICAL");
            activity.setCreatedAt(OffsetDateTime.now());
            activities.saveAndFlush(activity);

            Notification notification = new Notification();
            notification.setIncident(stale);
            notification.setRecipient(teamMembers.findById(teamMemberIds.stream().findFirst().orElseThrow()).orElseThrow());
            notification.setRecipientUser(users.findById(userIds.stream().findFirst().orElseThrow()).orElseThrow());
            notification.setType("STALE_WRITE");
            notification.setTitle("must roll back");
            notification.setMessage("must roll back");
            notification.setCreatedAt(OffsetDateTime.now());
            notifications.saveAndFlush(notification);

            stale.setPriority("CRITICAL");
            incidents.saveAndFlush(stale);
        }));

        assertEquals("HIGH", incidents.findById(id).orElseThrow().getPriority());
        assertEquals(0, activityCount(id, "STALE_WRITE"));
        assertEquals(0, notificationCount(id, "STALE_WRITE"));
    }

    @Test
    void schedulerContinuesAfterOneProcessorsTransactionFails() {
        long failingId = createOverdueIncident(false);
        long successfulId = createOverdueIncident(true);

        doAnswer(invocation -> {
            Incident incident = invocation.getArgument(0);
            if (incident.getId().equals(failingId)) throw new IllegalStateException("injected per-incident failure");
            return invocation.callRealMethod();
        }).when(incidentService).escalateIncident(any(Incident.class), any(OffsetDateTime.class));

        scheduler.checkOverdueIncidents();

        assertEquals("LOW", incidents.findById(failingId).orElseThrow().getPriority());
        assertEquals(0, activityCount(failingId, "ESCALATED"));
        assertEquals("MEDIUM", incidents.findById(successfulId).orElseThrow().getPriority());
        assertEquals(1, activityCount(successfulId, "ESCALATED"));
        assertEquals(1, notificationCount(successfulId, "ESCALATED"));
    }

    private long createOverdueIncident(boolean assigned) {
        OffsetDateTime now = OffsetDateTime.now();
        Long assignedTo = null;
        if (assigned) {
            String token = UUID.randomUUID().toString();
            TeamMember member = new TeamMember();
            member.setName("Integration test member");
            member.setEmail("member-" + token + "@example.test");
            member.setRole("ENGINEER");
            member.setCreatedAt(now);
            member = teamMembers.saveAndFlush(member);
            teamMemberIds.add(member.getId());

            User user = new User();
            user.setFullName("Integration test user");
            user.setEmail(member.getEmail());
            user.setPassword("integration-test-hash");
            user.setRole("ENGINEER");
            user.setEnabled(true);
            user.setCreatedAt(now);
            user = users.saveAndFlush(user);
            userIds.add(user.getId());
            assignedTo = member.getId();
        }

        Incident incident = new Incident();
        incident.setTitle("Escalation integration " + UUID.randomUUID());
        incident.setDescription("PostgreSQL escalation integration fixture");
        incident.setSeverity("HIGH");
        incident.setStatus("OPEN");
        incident.setServiceName("integration-test");
        incident.setPriority("LOW");
        incident.setCreatedAt(now);
        incident.setUpdatedAt(now);
        incident.setResolutionDueAt(now.minusMinutes(5));
        incident.setResponseDueAt(now.minusHours(1));
        incident.setAssignedToId(assignedTo);
        Incident saved = incidents.saveAndFlush(incident);
        incidentIds.add(saved.getId());
        return saved.getId();
    }

    private int activityCount(long id, String action) {
        return jdbc.queryForObject("select count(*) from incident_activities where incident_id = ? and action = ?", Integer.class, id, action);
    }

    private int notificationCount(long id, String type) {
        return jdbc.queryForObject("select count(*) from notifications where incident_id = ? and type = ?", Integer.class, id, type);
    }

    private int currentPostgresPid() {
        return jdbc.queryForObject("select pg_backend_pid()", Integer.class);
    }

    private void awaitDatabaseLockWait(int waitingPid, int blockingPid) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(LOCK_WAIT_TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            Boolean blocked = jdbc.queryForObject("""
                    select exists (
                        select 1 from pg_stat_activity
                        where pid = ? and wait_event_type = 'Lock'
                          and ? = any(pg_blocking_pids(pid))
                    )
                    """, Boolean.class, waitingPid, blockingPid);
            if (Boolean.TRUE.equals(blocked)) return;
            Thread.sleep(10);
        }
        fail("second PostgreSQL transaction did not become blocked by the first row lock");
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(LOCK_WAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("timed out waiting for integration-test coordination");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("integration-test worker interrupted", ex);
        }
    }
}
