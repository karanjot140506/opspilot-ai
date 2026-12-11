
package opspilot_backend.notification.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import opspilot_backend.notification.entity.Notification;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findByRecipientUser_IdOrderByCreatedAtDesc(Long userId);

    List<Notification> findByRecipientUser_IdAndReadFalseOrderByCreatedAtDesc(
            Long userId
    );

    long countByRecipientUser_IdAndReadFalse(Long userId);

    Optional<Notification> findByIdAndRecipientUser_Id(Long id, Long userId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("""
            update Notification n set n.read = true
            where n.recipientUser.id = :userId and n.read = false
            """)
    int markAllAsReadByRecipientUserId(Long userId);
}
