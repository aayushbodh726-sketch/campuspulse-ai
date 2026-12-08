package com.campuspulse.service;

import com.campuspulse.repository.AppUserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    public static final String WELCOME_SUBJECT =
            "Welcome to CampusPulse AI \u2014 Your Account Has Been Created!";
    public static final String RESET_SUBJECT =
            "CampusPulse AI \u2014 Reset Your Password";

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppUserRepository userRepository;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final String fromName;
    private final String frontendBaseUrl;
    private final long resetExpirationMinutes;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            AppUserRepository userRepository,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${app.mail.from:no-reply@campuspulse.ai}") String fromAddress,
            @Value("${app.mail.from-name:CampusPulse AI}") String fromName,
            @Value("${app.frontend.base-url:http://localhost:3000}") String frontendBaseUrl,
            @Value("${app.auth.reset-token-expiration-minutes:30}") long resetExpirationMinutes
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.userRepository = userRepository;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress != null && !fromAddress.isBlank()
                ? fromAddress.trim()
                : "no-reply@campuspulse.ai";
        this.fromName = fromName != null && !fromName.isBlank()
                ? fromName.trim()
                : "CampusPulse AI";
        this.frontendBaseUrl = frontendBaseUrl != null && !frontendBaseUrl.isBlank()
                ? frontendBaseUrl.trim().replaceAll("/+$", "")
                : "http://localhost:3000";
        this.resetExpirationMinutes = resetExpirationMinutes;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendWelcomeEmailOnce(UUID userId, String recipientEmail, String studentName) {
        if (!isMailSenderReady()) {
            return;
        }

        int claimed = userRepository.markWelcomeEmailSentIfNull(userId, Instant.now());
        if (claimed == 0) {
            log.debug("Welcome email already dispatched for userId={}", userId);
            return;
        }

        String displayName = normalizeName(studentName);
        String loginUrl = frontendBaseUrl + "/login";

        String plainText = buildWelcomePlainText(displayName, loginUrl);
        String html = buildWelcomeHtml(displayName, loginUrl);

        sendHtmlEmail(recipientEmail, WELCOME_SUBJECT, plainText, html, "welcome");
    }

    public void sendPasswordResetEmail(String recipientEmail, String fullName, String rawResetToken) {
        if (!isMailSenderReady()) {
            return;
        }

        String displayName = normalizeName(fullName);
        String encodedToken = URLEncoder.encode(rawResetToken, StandardCharsets.UTF_8);
        String resetUrl = frontendBaseUrl + "/reset-password?token=" + encodedToken;

        String plainText = buildResetPlainText(displayName, resetUrl);
        String html = buildResetHtml(displayName, resetUrl);

        sendHtmlEmail(recipientEmail, RESET_SUBJECT, plainText, html, "password-reset");
    }

    private boolean isMailSenderReady() {
        if (!mailEnabled) {
            return false;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.info("JavaMailSender bean not configured; skipping email dispatch");
            return false;
        }
        if (sender instanceof JavaMailSenderImpl impl) {
            boolean hasUser = impl.getUsername() != null && !impl.getUsername().isBlank();
            boolean hasPassword = impl.getPassword() != null && !impl.getPassword().isBlank();
            if (!hasUser || !hasPassword) {
                log.info("SMTP credentials (MAIL_USERNAME / MAIL_PASSWORD) not configured; skipping email dispatch");
                return false;
            }
        }
        return true;
    }

    private void sendHtmlEmail(
            String to,
            String subject,
            String plainText,
            String htmlBody,
            String category
    ) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return;
        }

        try {
            MimeMessage message = sender.createMimeMessage();
            if (message == null) {
                message = new MimeMessage((Session) null);
            }
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(fromAddress, fromName, StandardCharsets.UTF_8.name()));
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, htmlBody);

            sender.send(message);
            log.info("Dispatched {} email successfully", category);
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.warn("Failed to deliver {} email: {}", category, ex.getMessage());
        }
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            return "Student";
        }
        return name.trim();
    }

    private String buildWelcomePlainText(String studentName, String loginUrl) {
        return """
                Hello %s,

                Welcome to CampusPulse AI!

                Your student account has been successfully created. You can now sign in with your university email to report campus issues, track resolution progress, and receive real-time updates from campus departments.

                Sign in here: %s

                Best regards,
                CampusPulse AI Team
                """.formatted(studentName, loginUrl);
    }

    private String buildWelcomeHtml(String studentName, String loginUrl) {
        String safeName = HtmlUtils.htmlEscape(studentName);
        String safeLoginUrl = HtmlUtils.htmlEscape(loginUrl);
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;background-color:#f5f7fb;font-family:'DM Sans',Arial,sans-serif;color:#152543;">
                  <div style="max-width:560px;margin:32px auto;background:#ffffff;border-radius:20px;border:1px solid #e2e8f0;padding:32px;">
                    <div style="margin-bottom:20px;">
                      <span style="display:inline-block;padding:4px 10px;border-radius:999px;background:#eff6ff;color:#2563eb;font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;">CampusPulse AI</span>
                    </div>
                    <h1 style="margin:0 0 12px;font-size:22px;color:#152543;">Welcome to CampusPulse AI!</h1>
                    <p style="margin:0 0 14px;font-size:15px;line-height:1.6;">Hello %s,</p>
                    <p style="margin:0 0 14px;font-size:14px;line-height:1.6;color:#475569;">
                      Your student account has been successfully created. You can now sign in with your university email to report campus issues, track resolution progress, and stay updated with official campus announcements.
                    </p>
                    <div style="margin:24px 0;">
                      <a href="%s" style="display:inline-block;background-color:#2563eb;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:12px 22px;border-radius:12px;">
                        Sign In to CampusPulse AI
                      </a>
                    </div>
                    <p style="margin:0;font-size:13px;line-height:1.6;color:#64748b;">
                      Best regards,<br/>
                      <strong>CampusPulse AI Team</strong>
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, safeLoginUrl);
    }

    private String buildResetPlainText(String fullName, String resetUrl) {
        return """
                Hello %s,

                We received a request to reset the password for your CampusPulse AI account.

                Use the secure, single-use link below to choose a new password (valid for %d minutes):
                %s

                If you did not request a password reset, you can safely ignore this email. Your existing password will remain unchanged.

                Best regards,
                CampusPulse AI Team
                """.formatted(fullName, resetExpirationMinutes, resetUrl);
    }

    private String buildResetHtml(String fullName, String resetUrl) {
        String safeName = HtmlUtils.htmlEscape(fullName);
        String safeResetUrl = HtmlUtils.htmlEscape(resetUrl);
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;background-color:#f5f7fb;font-family:'DM Sans',Arial,sans-serif;color:#152543;">
                  <div style="max-width:560px;margin:32px auto;background:#ffffff;border-radius:20px;border:1px solid #e2e8f0;padding:32px;">
                    <div style="margin-bottom:20px;">
                      <span style="display:inline-block;padding:4px 10px;border-radius:999px;background:#eff6ff;color:#2563eb;font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;">CampusPulse AI</span>
                    </div>
                    <h1 style="margin:0 0 12px;font-size:22px;color:#152543;">Reset your password</h1>
                    <p style="margin:0 0 14px;font-size:15px;line-height:1.6;">Hello %s,</p>
                    <p style="margin:0 0 14px;font-size:14px;line-height:1.6;color:#475569;">
                      We received a request to reset the password for your CampusPulse AI account. Click the button below to set a new password. This secure single-use link expires in <strong>%d minutes</strong>.
                    </p>
                    <div style="margin:24px 0;">
                      <a href="%s" style="display:inline-block;background-color:#2563eb;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:12px 22px;border-radius:12px;">
                        Reset Password
                      </a>
                    </div>
                    <p style="margin:0 0 14px;font-size:12px;line-height:1.5;color:#64748b;word-break:break-all;">
                      If the button does not work, copy and paste this link into your browser:<br/>
                      %s
                    </p>
                    <p style="margin:0;font-size:12px;line-height:1.6;color:#94a3b8;">
                      If you did not request this change, you can safely ignore this message.
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, resetExpirationMinutes, safeResetUrl, safeResetUrl);
    }
}
