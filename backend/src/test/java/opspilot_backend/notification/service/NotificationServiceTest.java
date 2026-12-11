package opspilot_backend.notification.service;

import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;
import opspilot_backend.notification.entity.Notification;
import opspilot_backend.notification.repository.NotificationRepository;
import opspilot_backend.team.entity.TeamMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(42L);
        user.setEmail("operator@example.test");
        lenient().when(userRepository.findAllByNormalizedEmail("operator@example.test"))
                .thenReturn(List.of(user));
    }

    @Test
    void listAndUnreadCountAreScopedToAuthenticatedApplicationUser() {
        when(notificationRepository.findByRecipientUser_IdOrderByCreatedAtDesc(42L))
                .thenReturn(List.of());
        when(notificationRepository.countByRecipientUser_IdAndReadFalse(42L))
                .thenReturn(0L);

        assertTrue(notificationService.getNotifications("operator@example.test").isEmpty());
        assertEquals(0L, notificationService.getUnreadCount("operator@example.test"));

        verify(notificationRepository)
                .findByRecipientUser_IdOrderByCreatedAtDesc(42L);
        verify(notificationRepository).countByRecipientUser_IdAndReadFalse(42L);
    }

    @Test
    void cannotMarkNotificationOwnedByAnotherUserAsRead() {
        when(notificationRepository.findByIdAndRecipientUser_Id(9L, 42L))
                .thenReturn(Optional.empty());

        assertFalse(notificationService.markAsRead(9L, "operator@example.test"));
        verify(notificationRepository, never()).findById(9L);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void markingAllReadUsesAuthenticatedUserOwner() {
        notificationService.markAllAsRead("operator@example.test");

        verify(notificationRepository).markAllAsReadByRecipientUserId(42L);
    }

    @Test
    void assignmentNotificationMapsOnlyAnUnambiguousEmailAndKeepsTeamRecipient() {
        TeamMember teamMember = new TeamMember();
        teamMember.setId(7L);
        teamMember.setEmail(" OPERATOR@example.test ");
        when(userRepository.findAllByNormalizedEmail(" OPERATOR@example.test "))
                .thenReturn(List.of(user));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Notification notification = notificationService.createNotification(
                null, teamMember, "ASSIGNED", "Assigned", "Details");

        assertSame(teamMember, notification.getRecipient());
        assertSame(user, notification.getRecipientUser());
    }

    @Test
    void ambiguousEmailLeavesNotificationStoredWithoutApplicationUserOwner() {
        TeamMember teamMember = new TeamMember();
        teamMember.setId(7L);
        teamMember.setEmail("operator@example.test");
        User duplicate = new User();
        duplicate.setId(43L);
        duplicate.setEmail("OPERATOR@example.test");
        when(userRepository.findAllByNormalizedEmail("operator@example.test"))
                .thenReturn(List.of(user, duplicate));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Notification notification = notificationService.createNotification(
                null, teamMember, "ASSIGNED", "Assigned", "Details");

        assertSame(teamMember, notification.getRecipient());
        assertNull(notification.getRecipientUser());
        verify(notificationRepository).save(notification);
    }

    @Test
    void authenticatedIdentityMustResolveToExactlyOneUser() {
        when(userRepository.findAllByNormalizedEmail("ambiguous@example.test"))
                .thenReturn(List.of(user, new User()));

        assertThrows(IllegalStateException.class,
                () -> notificationService.getUnreadCount("ambiguous@example.test"));
        verify(notificationRepository, never()).countByRecipientUser_IdAndReadFalse(any());
    }
}
