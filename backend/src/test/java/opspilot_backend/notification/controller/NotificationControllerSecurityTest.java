package opspilot_backend.notification.controller;

import opspilot_backend.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = NotificationControllerSecurityTest.TestSecurityConfiguration.class)
@WebAppConfiguration
class NotificationControllerSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private NotificationService notificationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reset(notificationService);
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void notificationEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listUsesAuthenticatedPrincipalEvenIfRecipientIdIsSupplied() throws Exception {
        mockMvc.perform(get("/api/notifications")
                        .param("recipientId", "999")
                        .with(user("alice@example.test")))
                .andExpect(status().isOk());

        verify(notificationService).getNotifications("alice@example.test");
    }

    @Test
    void crossUserReadAttemptReturnsNotFound() throws Exception {
        when(notificationService.markAsRead(81L, "alice@example.test"))
                .thenReturn(false);

        mockMvc.perform(patch("/api/notifications/81/read")
                        .with(user("alice@example.test")))
                .andExpect(status().isNotFound());

        verify(notificationService).markAsRead(81L, "alice@example.test");
    }

    @Test
    void markAllReadDoesNotAcceptCallerSelectedRecipient() throws Exception {
        mockMvc.perform(patch("/api/notifications/read-all")
                        .param("recipientId", "999")
                        .with(user("alice@example.test")))
                .andExpect(status().isNoContent());

        verify(notificationService).markAllAsRead("alice@example.test");
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class TestSecurityConfiguration {
        @Bean
        NotificationController notificationController(NotificationService notificationService) {
            return new NotificationController(notificationService);
        }

        @Bean
        NotificationService notificationService() {
            return mock(NotificationService.class);
        }

        @Bean
        SecurityFilterChain notificationTestSecurity(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .httpBasic(basic -> {})
                    .build();
        }
    }
}
