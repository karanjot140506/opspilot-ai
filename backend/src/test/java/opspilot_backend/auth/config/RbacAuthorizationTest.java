package opspilot_backend.auth.config;

import opspilot_backend.ai.controller.EmbeddingTestController;
import opspilot_backend.ai.controller.KnowledgeDocumentController;
import opspilot_backend.ai.service.EmbeddingService;
import opspilot_backend.ai.service.KnowledgeIngestionService;
import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.auth.controller.AdminUserController;
import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;
import opspilot_backend.auth.service.UserManagementService;
import opspilot_backend.incident.controller.IncidentController;
import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.service.IncidentService;
import opspilot_backend.team.controller.TeamMemberController;
import opspilot_backend.team.dto.CreateTeamMemberRequest;
import opspilot_backend.team.entity.TeamMember;
import opspilot_backend.team.service.TeamMemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = RbacAuthorizationTest.TestSecurityConfiguration.class)
@WebAppConfiguration
class RbacAuthorizationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private IncidentService incidentService;
    @Autowired private TeamMemberService teamMemberService;
    @Autowired private KnowledgeIngestionService ingestionService;
    @Autowired private UserRepository userRepository;
    @Autowired private EmbeddingService embeddingService;
    @Autowired private UserManagementService userManagementService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reset(incidentService, teamMemberService, ingestionService,
                userRepository, embeddingService, userManagementService);
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void engineerCanCreateIncident() throws Exception {
        when(incidentService.createIncident(any(Incident.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(incidentService.getSlaStatus(any(Incident.class))).thenReturn("ON_TRACK");

        mockMvc.perform(post("/api/incidents")
                        .with(user("engineer@example.test").roles("ENGINEER"))
                        .contentType("application/json")
                        .content("""
                                {"title":"API issue","description":"Issue details",
                                 "severity":"HIGH","serviceName":"api","priority":"HIGH"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void engineerIsForbiddenFromManagerAndAdminOperations() throws Exception {
        var engineer = user("engineer@example.test").roles("ENGINEER");

        mockMvc.perform(patch("/api/incidents/1/assign").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/incidents/1/priority").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/team-members").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/knowledge/documents").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/knowledge/documents/1").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/ai/test-embedding").with(engineer))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/users").with(engineer))
                .andExpect(status().isForbidden());

        verifyNoInteractions(incidentService, teamMemberService,
                ingestionService, embeddingService, userManagementService);
    }

    @Test
    void managerCanAssignIncidentAndCreateTeamMember() throws Exception {
        Incident incident = new Incident();
        incident.setId(1L);
        incident.setTitle("API issue");
        incident.setDescription("Issue details");
        incident.setSeverity("HIGH");
        incident.setStatus("OPEN");
        incident.setPriority("HIGH");
        incident.setServiceName("api");
        when(incidentService.assignIncident(1L, 5L)).thenReturn(incident);
        when(incidentService.getSlaStatus(incident)).thenReturn("ON_TRACK");

        mockMvc.perform(patch("/api/incidents/1/assign")
                        .with(user("manager@example.test").roles("MANAGER"))
                        .contentType("application/json")
                        .content("{\"teamMemberId\":5}"))
                .andExpect(status().isOk());

        TeamMember member = new TeamMember();
        member.setId(5L);
        member.setName("On-call");
        member.setEmail("oncall@example.test");
        member.setRole("SRE");
        when(teamMemberService.createTeamMember(any(CreateTeamMemberRequest.class)))
                .thenReturn(member);

        mockMvc.perform(post("/api/team-members")
                        .with(user("manager@example.test").roles("MANAGER"))
                        .contentType("application/json")
                        .content("""
                                {"name":"On-call","email":"oncall@example.test","role":"SRE"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void managerCannotDeleteKnowledgeDocumentsOrManageUsers() throws Exception {
        var manager = user("manager@example.test").roles("MANAGER");

        mockMvc.perform(delete("/api/knowledge/documents/1").with(manager))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/users/2/role").with(manager))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ingestionService, userManagementService);
    }

    @Test
    void managerCanUploadKnowledgeAndAdminCanUseDiagnosticAndDeleteDocuments() throws Exception {
        User user = new User();
        user.setId(7L);
        user.setEmail("manager@example.test");
        when(userRepository.findByEmail("manager@example.test"))
                .thenReturn(Optional.of(user));
        KnowledgeDocument document = new KnowledgeDocument();
        ReflectionTestUtils.setField(document, "id", 12L);
        document.setTitle("runbook.txt");
        document.setStatus("COMPLETED");
        when(ingestionService.ingestDocument(any(), eq(7L))).thenReturn(document);
        MockMultipartFile file = new MockMultipartFile(
                "file", "runbook.txt", "text/plain", "runbook".getBytes());

        mockMvc.perform(multipart("/api/knowledge/documents")
                        .file(file)
                        .with(user("manager@example.test").roles("MANAGER")))
                .andExpect(status().isCreated());

        when(embeddingService.generateEmbedding("sample"))
                .thenReturn(new float[]{1, 2, 3, 4, 5});
        mockMvc.perform(post("/api/ai/test-embedding")
                        .with(user("admin@example.test").roles("ADMIN"))
                        .contentType("application/json")
                        .content("{\"text\":\"sample\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/knowledge/documents/12")
                        .with(user("admin@example.test").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestSecurityConfiguration {
        @Bean IncidentController incidentController(IncidentService service) {
            return new IncidentController(service);
        }
        @Bean TeamMemberController teamMemberController(TeamMemberService service) {
            return new TeamMemberController(service);
        }
        @Bean KnowledgeDocumentController knowledgeDocumentController(
                KnowledgeIngestionService service, UserRepository users) {
            return new KnowledgeDocumentController(service, users);
        }
        @Bean EmbeddingTestController embeddingTestController(EmbeddingService service) {
            return new EmbeddingTestController(service);
        }
        @Bean AdminUserController adminUserController(UserManagementService service) {
            return new AdminUserController(service);
        }

        @Bean IncidentService incidentService() { return mock(IncidentService.class); }
        @Bean TeamMemberService teamMemberService() { return mock(TeamMemberService.class); }
        @Bean KnowledgeIngestionService ingestionService() { return mock(KnowledgeIngestionService.class); }
        @Bean UserRepository userRepository() { return mock(UserRepository.class); }
        @Bean EmbeddingService embeddingService() { return mock(EmbeddingService.class); }
        @Bean UserManagementService userManagementService() { return mock(UserManagementService.class); }

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/api/auth/**").permitAll()
                            .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                            .requestMatchers("/api/admin/**").hasRole("ADMIN")
                            .requestMatchers(org.springframework.http.HttpMethod.DELETE,
                                    "/api/knowledge/documents/**").hasRole("ADMIN")
                            .requestMatchers(org.springframework.http.HttpMethod.POST,
                                    "/api/knowledge/documents", "/api/team-members")
                                    .hasAnyRole("MANAGER", "ADMIN")
                            .requestMatchers(org.springframework.http.HttpMethod.PATCH,
                                    "/api/incidents/*/assign", "/api/incidents/*/priority")
                                    .hasAnyRole("MANAGER", "ADMIN")
                            .requestMatchers(org.springframework.http.HttpMethod.POST,
                                    "/api/ai/test-embedding").hasRole("ADMIN")
                            .requestMatchers("/api/**").authenticated()
                            .anyRequest().authenticated())
                    .httpBasic(basic -> {})
                    .build();
        }
    }
}
