
package opspilot_backend.incident.service;

import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.incident.activity.service.IncidentActivityService;
import opspilot_backend.notification.service.NotificationService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.Clock;
import java.util.List;

import opspilot_backend.team.entity.TeamMember;
import opspilot_backend.team.repository.TeamMemberRepository;

@Service
public class IncidentService {

        private final IncidentRepository incidentRepository;
        private final IncidentActivityService activityService;
        private final TeamMemberRepository teamMemberRepository;
        private final NotificationService notificationService;
        private final Clock clock;

        public IncidentService(
                        IncidentRepository incidentRepository,
                        IncidentActivityService activityService,
                        TeamMemberRepository teamMemberRepository,
                        NotificationService notificationService,
                        Clock clock) {
                this.incidentRepository = incidentRepository;
                this.activityService = activityService;
                this.teamMemberRepository = teamMemberRepository;
                this.notificationService = notificationService;
                this.clock = clock;
        }

        @Transactional
        public Incident createIncident(Incident incident) {
                OffsetDateTime now = OffsetDateTime.now(clock);

                incident.setId(null);
                incident.setStatus("OPEN");
                incident.setCreatedAt(now);
                incident.setUpdatedAt(now);

                incident.setResponseDueAt(
                                switch (incident.getPriority()) {
                                        case "CRITICAL" -> now.plusMinutes(5);
                                        case "HIGH" -> now.plusMinutes(15);
                                        case "MEDIUM" -> now.plusHours(1);
                                        case "LOW" -> now.plusHours(4);
                                        default -> throw new IllegalArgumentException("Invalid incident priority");
                                });

                incident.setResolutionDueAt(
                                switch (incident.getPriority()) {
                                        case "CRITICAL" -> now.plusHours(1);
                                        case "HIGH" -> now.plusHours(4);
                                        case "MEDIUM" -> now.plusHours(8);
                                        case "LOW" -> now.plusHours(24);
                                        default -> throw new IllegalArgumentException("Invalid incident priority");
                                });

                Incident savedIncident = incidentRepository.save(incident);

                activityService.recordActivity(
                                savedIncident.getId(),
                                "CREATED",
                                "Incident created: " + savedIncident.getTitle(),
                                null,
                                null);

                return savedIncident;
        }

        @Transactional
        public Incident assignIncident(Long incidentId, Long teamMemberId) {

                Incident incident = incidentRepository.findById(incidentId)
                                .orElseThrow(() -> new IncidentNotFoundException(incidentId));

                if ("RESOLVED".equals(incident.getStatus())) throw new IllegalArgumentException("Resolved incidents cannot be assigned");

                TeamMember member = teamMemberRepository.findById(teamMemberId)
                                .orElseThrow(() -> new IllegalArgumentException("Team member not found"));

                Long oldAssigneeId = incident.getAssignedToId();

                if (oldAssigneeId != null && oldAssigneeId.equals(teamMemberId)) {
                        return incident;
                }

                incident.setAssignedToId(teamMemberId);
                incident.setUpdatedAt(OffsetDateTime.now(clock));

                Incident savedIncident = incidentRepository.save(incident);

                activityService.recordActivity(
                                incidentId,
                                "ASSIGNED",
                                "Incident assigned to " + member.getName(),
                                oldAssigneeId == null ? null : oldAssigneeId.toString(),
                                teamMemberId.toString());

                notificationService.createNotification(
                                savedIncident,
                                member,
                                "ASSIGNED",
                                "Incident assigned to you",
                                "Incident #" + savedIncident.getId()
                                                + " - " + savedIncident.getTitle()
                                                + " has been assigned to you.");

                return savedIncident;
        }

        @Transactional(readOnly = true)
        public List<Incident> getAllIncidents() {
                return incidentRepository.findAll();
        }

        @Transactional(readOnly = true)
        public Incident getIncidentById(Long id) {
                return incidentRepository.findById(id)
                                .orElseThrow(() -> new IncidentNotFoundException(id));
        }

        @Transactional
        public Incident updateIncidentStatus(Long id, String newStatus) {
                Incident incident = incidentRepository.findById(id)
                                .orElseThrow(() -> new IncidentNotFoundException(id));

                if (newStatus == null ||
                                !List.of("OPEN", "IN_PROGRESS", "RESOLVED")
                                                .contains(newStatus.trim().toUpperCase())) {
                        throw new IllegalArgumentException(
                                        "Invalid status. Allowed values: OPEN, IN_PROGRESS, RESOLVED");
                }

                String oldStatus = incident.getStatus();
                String updatedStatus = newStatus.trim().toUpperCase();

                if (oldStatus.equals(updatedStatus)) {
                        return incident;
                }

                boolean allowed = switch (oldStatus) {
                        case "OPEN" -> List.of("IN_PROGRESS", "RESOLVED").contains(updatedStatus);
                        case "IN_PROGRESS" -> List.of("OPEN", "RESOLVED").contains(updatedStatus);
                        case "RESOLVED" -> "OPEN".equals(updatedStatus);
                        default -> false;
                };
                if (!allowed) throw new IllegalArgumentException("Unsupported incident status transition: " + oldStatus + " to " + updatedStatus);

                OffsetDateTime now = OffsetDateTime.now(clock);

                // Record the first response time only once
                if ("IN_PROGRESS".equals(updatedStatus)
                                && incident.getFirstResponseAt() == null) {
                        incident.setFirstResponseAt(now);
                }

                // Record resolution time when incident is resolved
                if ("RESOLVED".equals(updatedStatus)) {
                        incident.setResolvedAt(now);
                }

                // Clear resolution time when incident is reopened
                if ("OPEN".equals(updatedStatus)
                                && "RESOLVED".equals(oldStatus)) {
                        incident.setResolvedAt(null);
                        incident.setResolutionDueAt(now.plus(resolutionSla(incident.getPriority())));
                        incident.setEscalationLevel(0);
                        incident.setEscalationExhausted(false);
                        incident.setEscalationLastAt(null);
                }

                incident.setStatus(updatedStatus);
                incident.setUpdatedAt(now);

                Incident savedIncident = incidentRepository.save(incident);

                activityService.recordActivity(
                                savedIncident.getId(),
                                "STATUS_CHANGED",
                                "Status changed from " + oldStatus + " to " + updatedStatus,
                                oldStatus,
                                updatedStatus);

                return savedIncident;
        }

        @Transactional
        public Incident updateIncidentPriority(Long id, String newPriority) {

                Incident incident = incidentRepository.findById(id)
                                .orElseThrow(() -> new IncidentNotFoundException(id));

                if ("RESOLVED".equals(incident.getStatus())) throw new IllegalArgumentException("Resolved incidents cannot be reprioritized");

                if (newPriority == null ||
                                !List.of("CRITICAL", "HIGH", "MEDIUM", "LOW")
                                                .contains(newPriority.trim().toUpperCase())) {

                        throw new IllegalArgumentException(
                                        "Invalid priority. Allowed values: CRITICAL, HIGH, MEDIUM, LOW");
                }

                String oldPriority = incident.getPriority();
                String updatedPriority = newPriority.trim().toUpperCase();

                if (oldPriority.equals(updatedPriority)) {
                        return incident;
                }

                incident.setPriority(updatedPriority);
                incident.setUpdatedAt(OffsetDateTime.now(clock));

                Incident savedIncident = incidentRepository.save(incident);

                activityService.recordActivity(
                                savedIncident.getId(),
                                "PRIORITY_CHANGED",
                                "Priority changed from " + oldPriority + " to " + updatedPriority,
                                oldPriority,
                                updatedPriority);

                return savedIncident;
        }

        public String getSlaStatus(Incident incident) {

                OffsetDateTime now = OffsetDateTime.now(clock);

                if ("RESOLVED".equals(incident.getStatus())) {
                        return "COMPLETED";
                }

                if (incident.getResolutionDueAt() != null
                                && !now.isBefore(incident.getResolutionDueAt())) {
                        return "BREACHED";
                }

                if (incident.getResponseDueAt() != null
                                && incident.getFirstResponseAt() == null
                                && !now.isBefore(incident.getResponseDueAt())) {
                        return "BREACHED";
                }

                if ((incident.getResolutionDueAt() != null && !incident.getResolutionDueAt().isAfter(now.plusMinutes(30)))
                                || (incident.getResponseDueAt() != null && incident.getFirstResponseAt() == null
                                && !incident.getResponseDueAt().isAfter(now.plusMinutes(30)))) {
                        return "AT_RISK";
                }

                return "ON_TRACK";
        }

        @Transactional
        public void escalateIncident(Incident incident) {
                escalateIncident(incident, OffsetDateTime.now(clock));
        }

        @Transactional
        public void escalateIncident(Incident incident, OffsetDateTime now) {

                if ("RESOLVED".equals(incident.getStatus()) || incident.isEscalationExhausted()) {
                        return;
                }

                Integer currentLevel = incident.getEscalationLevel();

                if (currentLevel == null) {
                        currentLevel = 0;
                }

                String oldPriority = incident.getPriority();
                String newPriority;

                switch (oldPriority) {
                        case "LOW" -> newPriority = "MEDIUM";
                        case "MEDIUM" -> newPriority = "HIGH";
                        case "HIGH" -> newPriority = "CRITICAL";
                        default -> { markEscalationExhausted(incident, oldPriority, now); return; }
                }

                incident.setPriority(newPriority);
                incident.setEscalationLevel(currentLevel + 1);
                incident.setEscalationExhausted("CRITICAL".equals(newPriority));
                incident.setEscalationLastAt(now);
                incident.setUpdatedAt(now);

                Incident savedIncident = incidentRepository.save(incident);

                activityService.recordActivity(
                                savedIncident.getId(),
                                "ESCALATED",
                                "Incident automatically escalated from "
                                                + oldPriority + " to " + newPriority,
                                oldPriority,
                                newPriority);
                if (savedIncident.getAssignedToId() != null) {

                        teamMemberRepository.findById(savedIncident.getAssignedToId())
                                        .ifPresent(member -> notificationService.createNotification(
                                                        savedIncident,
                                                        member,
                                                        "ESCALATED",
                                                        "Incident escalated to " + newPriority,
                                                        "Incident #" + savedIncident.getId()
                                                                        + " - " + savedIncident.getTitle()
                                                                        + " was automatically escalated from "
                                                                        + oldPriority + " to " + newPriority
                                                                        + " because its resolution SLA was breached."));
                }
        }

        private void markEscalationExhausted(Incident incident, String priority, OffsetDateTime now) {
                if (incident.isEscalationExhausted() || "RESOLVED".equals(incident.getStatus())) return;
                incident.setEscalationExhausted(true);
                incident.setEscalationLastAt(now);
                incident.setUpdatedAt(now);
                Incident saved = incidentRepository.save(incident);
                activityService.recordActivity(saved.getId(), "ESCALATION_EXHAUSTED", "Incident reached maximum escalation priority " + priority, priority, priority);
                if (saved.getAssignedToId() != null) teamMemberRepository.findById(saved.getAssignedToId()).ifPresent(member ->
                        notificationService.createNotification(saved, member, "ESCALATION_EXHAUSTED", "Incident escalation exhausted", "Incident #" + saved.getId() + " has reached maximum escalation priority."));
        }

        private java.time.Duration resolutionSla(String priority) {
                return switch (priority) {
                        case "CRITICAL" -> java.time.Duration.ofHours(1);
                        case "HIGH" -> java.time.Duration.ofHours(4);
                        case "MEDIUM" -> java.time.Duration.ofHours(8);
                        case "LOW" -> java.time.Duration.ofHours(24);
                        default -> throw new IllegalArgumentException("Invalid incident priority");
                };
        }

}
