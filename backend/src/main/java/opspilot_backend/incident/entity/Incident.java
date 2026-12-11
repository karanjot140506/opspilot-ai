
package opspilot_backend.incident.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "escalation_exhausted", nullable = false)
    private boolean escalationExhausted = false;

    @Column(name = "escalation_last_at")
    private OffsetDateTime escalationLastAt;

    @Column(name = "escalation_level", nullable = false)
    private Integer escalationLevel = 0;

    @Column(name = "response_due_at")
    private OffsetDateTime responseDueAt;

    @Column(name = "resolution_due_at")
    private OffsetDateTime resolutionDueAt;

    @Column(name = "first_response_at")
    private OffsetDateTime firstResponseAt;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    @Column(name = "assigned_to_id")
    private Long assignedToId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "service_name", nullable = false, length = 100)
    private String serviceName;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(nullable = false, length = 20)
    private String priority = "MEDIUM";

    public Incident() {
    }

    public Long getId() {
        return id;
    }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public boolean isEscalationExhausted() { return escalationExhausted; }
    public void setEscalationExhausted(boolean escalationExhausted) { this.escalationExhausted = escalationExhausted; }
    public OffsetDateTime getEscalationLastAt() { return escalationLastAt; }
    public void setEscalationLastAt(OffsetDateTime escalationLastAt) { this.escalationLastAt = escalationLastAt; }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public Long getAssignedToId() {
        return assignedToId;
    }

    public void setAssignedToId(Long assignedToId) {
        this.assignedToId = assignedToId;
    }

    public OffsetDateTime getResponseDueAt() {
        return responseDueAt;
    }

    public void setResponseDueAt(OffsetDateTime responseDueAt) {
        this.responseDueAt = responseDueAt;
    }

    public OffsetDateTime getResolutionDueAt() {
        return resolutionDueAt;
    }

    public void setResolutionDueAt(OffsetDateTime resolutionDueAt) {
        this.resolutionDueAt = resolutionDueAt;
    }

    public OffsetDateTime getFirstResponseAt() {
        return firstResponseAt;
    }

    public void setFirstResponseAt(OffsetDateTime firstResponseAt) {
        this.firstResponseAt = firstResponseAt;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(OffsetDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public Integer getEscalationLevel() {
        return escalationLevel;
    }

    public void setEscalationLevel(Integer escalationLevel) {
        this.escalationLevel = escalationLevel;
    }
}
