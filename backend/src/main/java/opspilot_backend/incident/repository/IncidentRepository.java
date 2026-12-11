package opspilot_backend.incident.repository;

import opspilot_backend.incident.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    @Query("select i.id from Incident i where i.status <> 'RESOLVED' and i.resolutionDueAt <= :now and i.escalationExhausted = false and (i.escalationLastAt is null or i.escalationLastAt <= :escalationBefore)")
    List<Long> findOverdueIncidentIds(@Param("now") OffsetDateTime now, @Param("escalationBefore") OffsetDateTime escalationBefore);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Incident i where i.id = :id")
    java.util.Optional<Incident> findByIdForUpdate(@Param("id") Long id);
}
