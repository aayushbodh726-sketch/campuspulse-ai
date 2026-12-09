package com.campuspulse.controller;

import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AdminAuditLogRepository;
import com.campuspulse.repository.AnnouncementRepository;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.EmailVerificationTokenRepository;
import com.campuspulse.repository.NotificationRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.repository.TicketHistoryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private TicketHistoryRepository historyRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private CampusTicketRepository ticketRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
        userRepository.deleteAll();
    }

    @Test
    void registerCreatesStudentAccountWithHashedPasswordAndReturnsJwt() throws Exception {
        RegisterRequest request = new RegisterRequest(
                "Aayush Sharma",
                "aayush@university.edu",
                "CampusPass1"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("aayush@university.edu"))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.user.emailVerified").value(false));

        AppUser saved = userRepository.findByEmailIgnoreCase("aayush@university.edu").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("CampusPass1");
        assertThat(saved.isEmailVerified()).isFalse();
        assertThat(passwordEncoder.matches("CampusPass1", saved.getPasswordHash())).isTrue();
    }

    @Test
    void duplicateEmailRegistrationReturnsConflict() throws Exception {
        userRepository.save(new AppUser(
                "Existing Student",
                "existing@university.edu",
                passwordEncoder.encode("CampusPass1"),
                UserRole.STUDENT,
                null
        ));

        RegisterRequest request = new RegisterRequest(
                "Another Student",
                "EXISTING@university.edu",
                "CampusPass1"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void loginMeAndLogoutRevokesTokenAndBlocksReuse() throws Exception {
        // Unauthenticated request to protected route returns 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        userRepository.save(new AppUser(
                "Student User",
                "student@university.edu",
                passwordEncoder.encode("CampusPass1"),
                UserRole.STUDENT,
                null
        ));

        LoginRequest loginRequest = new LoginRequest("student@university.edu", "CampusPass1");
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = json.get("accessToken").asText();

        // Token works for /api/auth/me
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student@university.edu"))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Student cannot access /api/admin/**
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        // Logout invalidates token
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // Reusing revoked token fails with 401
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
