
package opspilot_backend.notification.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import opspilot_backend.incident.entity.Incident;
import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;
import opspilot_backend.notification.dto.NotificationResponse;
import opspilot_backend.notification.entity.Notification;
import opspilot_backend.notification.repository.NotificationRepository;
import opspilot_backend.team.entity.TeamMember;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Notification createNotification(
            Incident incident,
            TeamMember recipient,
            String type,
            String title,
            String message) {

        Notification notification = new Notification();

        notification.setIncident(incident);
        notification.setRecipient(recipient);
        List<User> recipientUsers = userRepository
                .findAllByNormalizedEmail(recipient.getEmail());
        if (recipientUsers.size() == 1) {
            notification.setRecipientUser(recipientUsers.get(0));
        }
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setCreatedAt(OffsetDateTime.now());

        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotifications(String authenticatedEmail) {
        User user = getAuthenticatedUser(authenticatedEmail);
        return notificationRepository
                .findByRecipientUser_IdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getUnreadNotifications(
            String authenticatedEmail) {
        User user = getAuthenticatedUser(authenticatedEmail);
        return notificationRepository
                .findByRecipientUser_IdAndReadFalseOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String authenticatedEmail) {
        User user = getAuthenticatedUser(authenticatedEmail);
        return notificationRepository
                .countByRecipientUser_IdAndReadFalse(user.getId());
    }

    @Transactional
    public boolean markAsRead(Long notificationId, String authenticatedEmail) {
        User user = getAuthenticatedUser(authenticatedEmail);
        Notification notification = notificationRepository
                .findByIdAndRecipientUser_Id(notificationId, user.getId())
                .orElse(null);
        if (notification == null) {
            return false;
        }
        notification.setRead(true);
        return true;
    }

    @Transactional
    public void markAllAsRead(String authenticatedEmail) {
        User user = getAuthenticatedUser(authenticatedEmail);
        notificationRepository.markAllAsReadByRecipientUserId(user.getId());
    }

    private User getAuthenticatedUser(String email) {
        List<User> matches = userRepository.findAllByNormalizedEmail(email);
        if (matches.size() != 1) {
            throw new IllegalStateException(
                    "Authenticated user identity is missing or ambiguous");
        }
        return matches.get(0);
    }
}
