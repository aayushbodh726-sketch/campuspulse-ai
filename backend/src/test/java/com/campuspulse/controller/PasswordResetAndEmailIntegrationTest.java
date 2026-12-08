package com.campuspulse.controller;

import com.campuspulse.dto.ForgotPasswordRequest;
import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.dto.ResetPasswordRequest;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.PasswordResetToken;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.service.AuthService;
import com.campuspulse.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetAndEmailIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @MockitoBean
    private JavaMailSender javaMailSender;

    @BeforeEach
    void setUp() {
        passwordResetTokenRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        userRepository.deleteAll();

        when(javaMailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    @Test
    void registrationSendsWelcomeEmailOnceWithStudentName() throws Exception {
        RegisterRequest request = new RegisterRequest(
                "Aayush Bodh",
                "aayush.bodh@university.edu",
                "CampusPass1"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value("aayush.bodh@university.edu"));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, timeout(3000).times(1)).send(captor.capture());

        MimeMessage sent = captor.getValue();
        assertThat(sent.getSubject()).isEqualTo(EmailService.WELCOME_SUBJECT);
        String bodyText = extractAllText(sent);
        assertThat(bodyText).contains("Hello Aayush Bodh,");
        assertThat(bodyText).contains("Welcome to CampusPulse AI!");

        AppUser user = userRepository.findByEmailIgnoreCase("aayush.bodh@university.edu").orElseThrow();
        assertThat(user.getWelcomeEmailSentAt()).isNotNull();

        // Duplicate invocation does not send a second welcome email
        emailService.sendWelcomeEmailOnce(user.getId(), user.getEmail(), user.getFullName());
        verify(javaMailSender, timeout(500).times(1)).send(any(MimeMessage.class));
    }

    @Test
    void smtpFailureDoesNotFailOrRollbackRegistration() throws Exception {
        doThrow(new MailSendException("Simulated SMTP outage"))
                .when(javaMailSender)
                .send(any(MimeMessage.class));

        RegisterRequest request = new RegisterRequest(
                "Resilient Student",
                "resilient@university.edu",
                "CampusPass1"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        verify(javaMailSender, timeout(3000).times(1)).send(any(MimeMessage.class));
        assertThat(userRepository.existsByEmailIgnoreCase("resilient@university.edu")).isTrue();
    }

    @Test
    void forgotPasswordReturnsGenericMessageForUnregisteredEmailWithoutSendingMail() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ForgotPasswordRequest("nobody@university.edu"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "If an account exists with this email address, you will receive a password reset link shortly."));

        verify(javaMailSender, never()).send(any(MimeMessage.class));
        assertThat(passwordResetTokenRepository.count()).isZero();
    }

    @Test
    void forgotAndResetPasswordEnforcesSingleUseSessionInvalidationAndRolePreservation() throws Exception {
        AppUser staffUser = userRepository.save(new AppUser(
                "Staff Member",
                "staff.member@university.edu",
                passwordEncoder.encode("OldCampus1"),
                UserRole.STAFF,
                null
        ));

        // Obtain existing JWT prior to password reset
        MvcResult initialLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("staff.member@university.edu", "OldCampus1"))))
                .andExpect(status().isOk())
                .andReturn();
        String preResetJwt = objectMapper.readTree(initialLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Request password reset
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ForgotPasswordRequest("staff.member@university.edu"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "If an account exists with this email address, you will receive a password reset link shortly."));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, timeout(3000).times(1)).send(captor.capture());

        String emailText = extractAllText(captor.getValue());
        assertThat(captor.getValue().getSubject()).isEqualTo(EmailService.RESET_SUBJECT);
        assertThat(emailText).contains("/reset-password?token=");

        Matcher matcher = TOKEN_PATTERN.matcher(emailText);
        assertThat(matcher.find()).isTrue();
        String rawToken = matcher.group(1);

        // Database stores only SHA-256 hash, never raw token
        List<PasswordResetToken> storedTokens = passwordResetTokenRepository.findAll();
        assertThat(storedTokens).hasSize(1);
        assertThat(storedTokens.get(0).getTokenHash()).isEqualTo(AuthService.sha256Hex(rawToken));
        assertThat(storedTokens.get(0).getTokenHash()).isNotEqualTo(rawToken);

        // Mismatched confirm password fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResetPasswordRequest(rawToken, "NewCampus2", "Different2"))))
                .andExpect(status().isBadRequest());

        // Valid reset succeeds
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResetPasswordRequest(rawToken, "NewCampus2", "NewCampus2"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Your password has been reset successfully. You can now sign in with your new password."));

        // Reusing already-used token fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResetPasswordRequest(rawToken, "AnotherPass3", "AnotherPass3"))))
                .andExpect(status().isBadRequest());

        // Pre-reset JWT is invalidated by tokenVersion increment
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + preResetJwt))
                .andExpect(status().isUnauthorized());

        // Old password fails login
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("staff.member@university.edu", "OldCampus1"))))
                .andExpect(status().isUnauthorized());

        // New password logs in and preserves STAFF role
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("staff.member@university.edu", "NewCampus2"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(staffUser.getId().toString()))
                .andExpect(jsonPath("$.user.role").value("STAFF"));
    }

    @Test
    void expiredPasswordResetTokenIsRejected() throws Exception {
        AppUser user = userRepository.save(new AppUser(
                "Expired Token User",
                "expired@university.edu",
                passwordEncoder.encode("CampusPass1"),
                UserRole.STUDENT,
                null
        ));

        String rawToken = "expired-test-token-value";
        passwordResetTokenRepository.save(new PasswordResetToken(
                user,
                AuthService.sha256Hex(rawToken),
                Instant.now().minusSeconds(60)
        ));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResetPasswordRequest(rawToken, "NewCampus2", "NewCampus2"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "This password reset link has expired. Please request a new one."));
    }

    private String extractAllText(MimeMessage message) throws Exception {
        return extractContent(message.getContent());
    }

    private String extractContent(Object content) throws Exception {
        if (content instanceof String str) {
            return str;
        }
        if (content instanceof Multipart multipart) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                sb.append(extractContent(part.getContent())).append('\n');
            }
            return sb.toString();
        }
        return content != null ? content.toString() : "";
    }
}
