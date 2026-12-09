package com.campuspulse.controller;

import com.campuspulse.dto.CreateTicketRequest;
import com.campuspulse.dto.ForgotPasswordRequest;
import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.dto.ResendVerificationRequest;
import com.campuspulse.dto.ResetPasswordRequest;
import com.campuspulse.dto.VerifyEmailRequest;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.EmailVerificationToken;
import com.campuspulse.entity.PasswordResetToken;
import com.campuspulse.entity.TicketCategory;
import com.campuspulse.entity.TicketImpact;
import com.campuspulse.entity.TicketUrgency;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AdminAuditLogRepository;
import com.campuspulse.repository.AnnouncementRepository;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.CampusTicketRepository;
import com.campuspulse.repository.DepartmentRepository;
import com.campuspulse.repository.EmailVerificationTokenRepository;
import com.campuspulse.repository.NotificationRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.repository.TicketCategoryRepository;
import com.campuspulse.repository.TicketHistoryRepository;
import com.campuspulse.service.AuthService;
import com.campuspulse.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PasswordResetAndEmailIntegrationTest.TestMailConfig.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:campuspulse_mail_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class PasswordResetAndEmailIntegrationTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private TicketHistoryRepository historyRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private CampusTicketRepository ticketRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private TicketCategoryRepository categoryRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private JavaMailSender javaMailSender;

    private TicketCategory wifiCategory;

    @TestConfiguration
    static class TestMailConfig {
        @Bean
        @Primary
        JavaMailSender javaMailSender() {
            return Mockito.mock(JavaMailSender.class);
        }
    }

    @BeforeEach
    void setUp() {
        Mockito.reset(javaMailSender);

        adminAuditLogRepository.deleteAll();
        historyRepository.deleteAll();
        notificationRepository.deleteAll();
        ticketRepository.deleteAll();
        announcementRepository.deleteAll();
        emailVerificationTokenRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        revokedTokenRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        departmentRepository.deleteAll();

        Department itDept = departmentRepository.save(
                new Department("IT Services", "it-services", "Campus Wi-Fi and labs")
        );
        wifiCategory = categoryRepository.save(new TicketCategory("IT & Wi-Fi", "it-wifi", itDept));

        when(javaMailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    @Test
    void registrationSupportsAllValidProvidersStartsUnverifiedAndSendsVerificationLink() throws Exception {
        List<String> providerEmails = List.of(
                "alex.student@gmail.com",
                "priya.patel@outlook.com",
                "marcus.lee@hotmail.com",
                "sara.kim@yahoo.com",
                "aayush.bodh@university.edu"
        );

        for (int i = 0; i < providerEmails.size(); i++) {
            String email = providerEmails.get(i);
            RegisterRequest request = new RegisterRequest(
                    "Student " + i,
                    email,
                    "CampusPass1"
            );

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.user.email").value(email))
                    .andExpect(jsonPath("$.user.emailVerified").value(false))
                    .andExpect(jsonPath("$.emailDelivery.sent").value(true))
                    .andExpect(jsonPath("$.emailDelivery.status").value("SENT"));
        }

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, times(providerEmails.size())).send(captor.capture());

        List<MimeMessage> sentMessages = captor.getAllValues();
        for (int i = 0; i < providerEmails.size(); i++) {
            MimeMessage sent = sentMessages.get(i);
            assertThat(sent.getAllRecipients()[0].toString()).isEqualTo(providerEmails.get(i));
            assertThat(sent.getSubject()).isEqualTo(EmailService.WELCOME_SUBJECT);
            String bodyText = extractAllText(sent);
            assertThat(bodyText).contains("Hello Student " + i + ",");
            assertThat(bodyText).contains("Welcome to CampusPulse AI!");
            assertThat(bodyText).contains("/verify-email?token=");
        }

        assertThat(emailVerificationTokenRepository.count()).isEqualTo(providerEmails.size());
    }

    @Test
    void unverifiedStudentCannotSubmitTicketUntilEmailLinkIsVerifiedAndLinkIsSingleUse() throws Exception {
        RegisterRequest request = new RegisterRequest(
                "Outlook Student",
                "student.verify@outlook.com",
                "CampusPass1"
        );

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.emailVerified").value(false))
                .andReturn();

        String studentJwt = objectMapper.readTree(regResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, times(1)).send(captor.capture());

        String bodyText = extractAllText(captor.getValue());
        Matcher matcher = TOKEN_PATTERN.matcher(bodyText);
        assertThat(matcher.find()).isTrue();
        String rawVerificationToken = matcher.group(1);

        // Database stores only SHA-256 hash, never raw token
        List<EmailVerificationToken> storedTokens = emailVerificationTokenRepository.findAll();
        assertThat(storedTokens).hasSize(1);
        assertThat(storedTokens.get(0).getTokenHash()).isEqualTo(AuthService.sha256Hex(rawVerificationToken));
        assertThat(storedTokens.get(0).getTokenHash()).isNotEqualTo(rawVerificationToken);

        CreateTicketRequest ticketReq = new CreateTicketRequest(
                wifiCategory.getId(),
                "Dormitory router unresponsive",
                "Access point in Block A fails to assign IP addresses.",
                "Block A Room 102",
                TicketImpact.SMALL_GROUP,
                TicketUrgency.SOON
        );

        // Unverified student cannot create tickets yet
        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ticketReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Please verify your email address before submitting a campus report. Check your inbox for the verification link."));

        // Verify ownership via token
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(rawVerificationToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("has been verified")));

        AppUser verifiedUser = userRepository.findByEmailIgnoreCase("student.verify@outlook.com").orElseThrow();
        assertThat(verifiedUser.isEmailVerified()).isTrue();
        assertThat(verifiedUser.getEmailVerifiedAt()).isNotNull();

        // Single-use link cannot be replayed
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(rawVerificationToken))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This email verification link has already been used."));

        // Verified student can now submit campus tickets
        mockMvc.perform(post("/api/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ticketReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dormitory router unresponsive"));
    }

    @Test
    void expiredVerificationTokenIsRejectedAndResendIssuesFreshLink() throws Exception {
        AppUser user = new AppUser(
                "Yahoo Student",
                "yahoo.student@yahoo.com",
                passwordEncoder.encode("CampusPass1"),
                UserRole.STUDENT,
                null
        );
        user.setEmailVerified(false);
        user = userRepository.save(user);

        String expiredRawToken = "expired-verification-token";
        emailVerificationTokenRepository.save(new EmailVerificationToken(
                user,
                AuthService.sha256Hex(expiredRawToken),
                Instant.now().minusSeconds(120)
        ));

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(expiredRawToken))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "This email verification link has expired. Please request a new verification email."));

        clearInvocations(javaMailSender);

        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResendVerificationRequest("yahoo.student@yahoo.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailDelivery.sent").value(true))
                .andExpect(jsonPath("$.emailDelivery.status").value("SENT"));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo(EmailService.VERIFICATION_SUBJECT);
        assertThat(captor.getValue().getAllRecipients()[0].toString()).isEqualTo("yahoo.student@yahoo.com");

        Matcher matcher = TOKEN_PATTERN.matcher(extractAllText(captor.getValue()));
        assertThat(matcher.find()).isTrue();
        String freshRawToken = matcher.group(1);

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(freshRawToken))))
                .andExpect(status().isOk());

        assertThat(userRepository.findByEmailIgnoreCase("yahoo.student@yahoo.com").orElseThrow().isEmailVerified())
                .isTrue();
    }

    @Test
    void smtpFailureReturnsClearDeliveryFeedbackWithoutRollingBackRegistration() throws Exception {
        doThrow(new MailSendException("Simulated SMTP outage"))
                .when(javaMailSender)
                .send(any(MimeMessage.class));

        RegisterRequest request = new RegisterRequest(
                "Resilient Student",
                "resilient@hotmail.com",
                "CampusPass1"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.emailVerified").value(false))
                .andExpect(jsonPath("$.emailDelivery.sent").value(false))
                .andExpect(jsonPath("$.emailDelivery.status").value("FAILED"))
                .andExpect(jsonPath("$.emailDelivery.message").value(
                        containsString("We could not deliver the email to resilient@hotmail.com")));

        verify(javaMailSender, times(1)).send(any(MimeMessage.class));
        assertThat(userRepository.existsByEmailIgnoreCase("resilient@hotmail.com")).isTrue();

        // Resend verification also surfaces delivery failure explicitly
        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResendVerificationRequest("resilient@hotmail.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailDelivery.sent").value(false))
                .andExpect(jsonPath("$.emailDelivery.status").value("FAILED"))
                .andExpect(jsonPath("$.message").value(
                        containsString("We could not deliver the email to resilient@hotmail.com")));

        // Forgot password also reports delivery failure for an existing active user
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ForgotPasswordRequest("resilient@hotmail.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailDelivery.sent").value(false))
                .andExpect(jsonPath("$.emailDelivery.status").value("FAILED"))
                .andExpect(jsonPath("$.message").value(
                        containsString("We could not deliver the email to resilient@hotmail.com")));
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
        AppUser staffUser = new AppUser(
                "Staff Member",
                "staff.member@gmail.com",
                passwordEncoder.encode("OldCampus1"),
                UserRole.STAFF,
                null
        );
        staffUser.setEmailVerified(true);
        staffUser = userRepository.save(staffUser);

        // Obtain existing JWT prior to password reset
        MvcResult initialLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("staff.member@gmail.com", "OldCampus1"))))
                .andExpect(status().isOk())
                .andReturn();
        String preResetJwt = objectMapper.readTree(initialLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Request password reset
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ForgotPasswordRequest("staff.member@gmail.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "If an account exists with this email address, you will receive a password reset link shortly."));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender, times(1)).send(captor.capture());

        String emailText = extractAllText(captor.getValue());
        assertThat(captor.getValue().getSubject()).isEqualTo(EmailService.RESET_SUBJECT);
        assertThat(captor.getValue().getAllRecipients()[0].toString()).isEqualTo("staff.member@gmail.com");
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
                                new LoginRequest("staff.member@gmail.com", "OldCampus1"))))
                .andExpect(status().isUnauthorized());

        // New password logs in and preserves STAFF role
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("staff.member@gmail.com", "NewCampus2"))))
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
