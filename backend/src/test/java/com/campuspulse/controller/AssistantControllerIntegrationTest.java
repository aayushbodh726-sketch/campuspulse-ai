package com.campuspulse.controller;

import com.campuspulse.dto.AssistantDtos;
import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.CampusFaq;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.UpstreamServiceException;
import com.campuspulse.repository.AdminAuditLogRepository;
import com.campuspulse.repository.AnnouncementRepository;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusFaqRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.repository.EmailVerificationTokenRepository;
import com.campuspulse.repository.NotificationRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.repository.TicketCategoryRepository;
import com.campuspulse.repository.TicketHistoryRepository;
import com.campuspulse.security.JwtService;
import com.campuspulse.security.UserPrincipal;
import com.campuspulse.service.GeminiGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:campuspulse_assistant_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class AssistantControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TicketCategoryRepository categoryRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private CampusTicketRepository ticketRepository;

    @Autowired
    private TicketHistoryRepository historyRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private CampusFaqRepository faqRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @MockitoBean
    private GeminiGateway geminiGateway;

    private TicketCategory wifiCategory;
    private TicketCategory safetyCategory;
    private String studentAToken;
    private String studentBToken;
    private String itStaffToken;

    @BeforeEach
    void setUp() {
        adminAuditLogRepository.deleteAll();
        historyRepository.deleteAll();
        notificationRepository.deleteAll();
        ticketRepository.deleteAll();
        announcementRepository.deleteAll();
        emailVerificationTokenRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        faqRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();

        Department itDept = departmentRepository.save(
                new Department("IT Services", "it-services", "Campus Wi-Fi and labs")
        );
        Department safetyDept = departmentRepository.save(
                new Department("Campus Safety", "campus-safety", "Security and safety")
        );

        wifiCategory = categoryRepository.save(new TicketCategory("IT & Wi-Fi", "it-wifi", itDept));
        safetyCategory = categoryRepository.save(new TicketCategory("Campus Safety", "campus-safety", safetyDept));

        faqRepository.save(new CampusFaq(
                "How is ticket priority calculated?",
                "Priority uses impact and urgency with 4h Critical, 24h High, 72h Medium, and 120h Low SLA targets.",
                "SLA & Policy"
        ));

        String encoded = passwordEncoder.encode("CampusPass1");
        AppUser studentA = new AppUser("Student A", "studenta@university.edu", encoded, UserRole.STUDENT, null);
        studentA.setEmailVerified(true);
        studentA = userRepository.save(studentA);

        AppUser studentB = new AppUser("Student B", "studentb@university.edu", encoded, UserRole.STUDENT, null);
        studentB.setEmailVerified(true);
        studentB = userRepository.save(studentB);

        AppUser itStaff = new AppUser("IT Staff", "itstaff@university.edu", encoded, UserRole.STAFF, itDept);
        itStaff.setEmailVerified(true);
        itStaff = userRepository.save(itStaff);

        studentAToken = jwtService.generateToken(new UserPrincipal(studentA)).token();
        studentBToken = jwtService.generateToken(new UserPrincipal(studentB)).token();
        itStaffToken = jwtService.generateToken(new UserPrincipal(itStaff)).token();
    }

    @Test
    void requiresAuthenticationForAssistantEndpoints() throws Exception {
        mockMvc.perform(get("/api/assistant/faqs"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AssistantDtos.AskRequest("How do I report Wi-Fi issues?", List.of()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void scopesStudentPromptContextToOwnTicketsAndVerifiedFaqs() throws Exception {
        // Student A creates an IT ticket
        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                wifiCategory.getId(),
                                "Student A Dorm Wi-Fi Drop",
                                "North Hall Room 204 loses Wi-Fi every evening.",
                                "North Hall 204",
                                TicketImpact.INDIVIDUAL,
                                TicketUrgency.SOON
                        ))))
                .andExpect(status().isCreated());

        // Student B creates a confidential Safety ticket
        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                safetyCategory.getId(),
                                "Confidential Student B Gate Issue",
                                "Private security keypad malfunction reported by Student B.",
                                "West Gate",
                                TicketImpact.MANY,
                                TicketUrgency.URGENT
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/assistant/faqs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].category").value("SLA & Policy"));

        when(geminiGateway.generateContent(anyString(), anyList()))
                .thenReturn(new GeminiGateway.GeminiResult(
                        "Your Wi-Fi ticket in North Hall 204 is currently SUBMITTED with a 72h Medium SLA.",
                        "gemini-4-hydrogen"
                ));

        mockMvc.perform(post("/api/assistant/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssistantDtos.AskRequest(
                                "What is the status of my Wi-Fi ticket?",
                                List.of()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("gemini-4-hydrogen"))
                .andExpect(jsonPath("$.groundedSources", hasItem("SLA & Policy")))
                .andExpect(jsonPath("$.groundedSources", hasItem("Authorized Ticket Scope (STUDENT)")));

        ArgumentCaptor<String> systemInstructionCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiGateway).generateContent(systemInstructionCaptor.capture(), anyList());

        String promptContext = systemInstructionCaptor.getValue();
        assertThat(promptContext).contains("Student A Dorm Wi-Fi Drop");
        assertThat(promptContext).contains("How is ticket priority calculated?");
        assertThat(promptContext).doesNotContain("Confidential Student B Gate Issue");
    }

    @Test
    void validatesAskInputAndPropagatesUpstreamErrorsExplicitly() throws Exception {
        mockMvc.perform(post("/api/assistant/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AssistantDtos.AskRequest("   ", List.of()))))
                .andExpect(status().isBadRequest());

        when(geminiGateway.generateContent(anyString(), anyList()))
                .thenThrow(new UpstreamServiceException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Gemini AI assistant is not configured on the server."
                ));

        mockMvc.perform(post("/api/assistant/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssistantDtos.AskRequest(
                                "How do I escalate an overdue ticket?",
                                List.of()
                        ))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Gemini AI assistant is not configured on the server."));
    }

    @Test
    void enforcesRoleAndDepartmentScopingForAnalyticsAiBriefing() throws Exception {
        // Student cannot request operational AI briefings
        mockMvc.perform(post("/api/analytics/ai-summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        // Seed one IT ticket and one Safety ticket
        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                wifiCategory.getId(),
                                "Lab Router Offline",
                                "Switch offline in Lab 101.",
                                "Lab 101",
                                TicketImpact.MANY,
                                TicketUrgency.URGENT
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTicketRequest(
                                safetyCategory.getId(),
                                "Safety Camera Offline",
                                "Camera offline near South Gate.",
                                "South Gate",
                                TicketImpact.MANY,
                                TicketUrgency.URGENT
                        ))))
                .andExpect(status().isCreated());

        when(geminiGateway.generateContent(anyString(), anyList()))
                .thenReturn(new GeminiGateway.GeminiResult(
                        "1. Campus currently has 2 open tickets and 0 overdue.\n2. Volume is split between IT & Wi-Fi and Campus Safety.\n3. No 90-day recurring clusters yet.",
                        "gemini-4-hydrogen"
                ));

        mockMvc.perform(post("/api/analytics/ai-summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + itStaffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("gemini-4-hydrogen"))
                .andExpect(jsonPath("$.summary").isNotEmpty());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GeminiGateway.GeminiTurn>> turnsCaptor = ArgumentCaptor.forClass(List.class);
        verify(geminiGateway).generateContent(anyString(), turnsCaptor.capture());

        String metricsPrompt = turnsCaptor.getValue().get(0).text();
        assertThat(metricsPrompt).contains("IT Services");
        assertThat(metricsPrompt).contains("Campus Safety");
        assertThat(metricsPrompt).contains("Total tickets: 2");
    }

    @Test
    void categorizesTicketsForStaffAndRejectsStudents() throws Exception {
        AssistantDtos.CategorizeTicketRequest request = new AssistantDtos.CategorizeTicketRequest(
                "Core Wi-Fi Router Down",
                "Whole academic wing cannot connect to campus wireless.",
                "Science Hall"
        );

        mockMvc.perform(post("/api/assistant/categorize")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        when(geminiGateway.generateContent(anyString(), anyList()))
                .thenReturn(new GeminiGateway.GeminiResult(
                        "{\"categorySlug\":\"it-wifi\",\"suggestedPriority\":\"HIGH\",\"rationale\":\"Campus-wide wireless disruption routes to IT Services.\"}",
                        "gemini-4-hydrogen"
                ));

        mockMvc.perform(post("/api/assistant/categorize")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + itStaffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categorySlug").doesNotExist())
                .andExpect(jsonPath("$.categoryName").value("IT & Wi-Fi"))
                .andExpect(jsonPath("$.departmentName").value("IT Services"))
                .andExpect(jsonPath("$.suggestedPriority").value("HIGH"));
    }
}
