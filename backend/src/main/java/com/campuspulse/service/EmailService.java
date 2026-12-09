package com.campuspulse.service;

import com.campuspulse.dto.EmailDeliveryOutcome;
import com.campuspulse.repository.AppUserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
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
    public static final String VERIFICATION_SUBJECT =
            "CampusPulse AI \u2014 Verify Your Email Address";
    public static final String RESET_SUBJECT =
            "CampusPulse AI \u2014 Reset Your Password";

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppUserRepository userRepository;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final String fromName;
    private final String frontendBaseUrl;
    private final long resetExpirationMinutes;
    private final long verificationExpirationHours;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            AppUserRepository userRepository,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${app.mail.from:}") String fromAddress,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${app.mail.from-name:CampusPulse AI}") String fromName,
            @Value("${app.frontend.base-url:http://localhost:3000}") String frontendBaseUrl,
            @Value("${app.auth.reset-token-expiration-minutes:30}") long resetExpirationMinutes,
            @Value("${app.auth.email-verification-expiration-hours:24}") long verificationExpirationHours
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.userRepository = userRepository;
        this.mailEnabled = mailEnabled;
        if (fromAddress != null && !fromAddress.isBlank()) {
            this.fromAddress = fromAddress.trim();
        } else if (mailUsername != null && !mailUsername.isBlank()) {
            this.fromAddress = mailUsername.trim();
        } else {
            this.fromAddress = "no-reply@campuspulse.ai";
        }
        this.fromName = fromName != null && !fromName.isBlank()
                ? fromName.trim()
                : "CampusPulse AI";
        this.frontendBaseUrl = frontendBaseUrl != null && !frontendBaseUrl.isBlank()
                ? frontendBaseUrl.trim().replaceAll("/+$", "")
                : "http://localhost:3000";
        this.resetExpirationMinutes = resetExpirationMinutes;
        this.verificationExpirationHours = verificationExpirationHours;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public EmailDeliveryOutcome sendRegistrationWelcomeAndVerification(
            UUID userId,
            String recipientEmail,
            String studentName,
            String rawVerificationToken
    ) {
        EmailDeliveryOutcome readinessError = checkMailSenderReadiness();
        if (readinessError != null) {
            return readinessError;
        }

        String displayName = normalizeName(studentName);
        String encodedToken = URLEncoder.encode(rawVerificationToken, StandardCharsets.UTF_8);
        String verifyUrl = frontendBaseUrl + "/verify-email?token=" + encodedToken;
        String loginUrl = frontendBaseUrl + "/login";

        String plainText = buildWelcomeAndVerificationPlainText(displayName, verifyUrl, loginUrl);
        String html = buildWelcomeAndVerificationHtml(displayName, verifyUrl, loginUrl);

        EmailDeliveryOutcome outcome = sendHtmlEmail(
                recipientEmail,
                WELCOME_SUBJECT,
                plainText,
                html,
                "registration-welcome-verification"
        );

        if (outcome.sent()) {
            userRepository.markWelcomeEmailSentIfNull(userId, Instant.now());
            return EmailDeliveryOutcome.delivered(
                    "We sent a welcome and verification email to " + recipientEmail
                            + ". Please click the verification link in your inbox to verify ownership."
            );
        }
        return outcome;
    }

    public EmailDeliveryOutcome sendEmailVerification(
            String recipientEmail,
            String studentName,
            String rawVerificationToken
    ) {
        EmailDeliveryOutcome readinessError = checkMailSenderReadiness();
        if (readinessError != null) {
            return readinessError;
        }

        String displayName = normalizeName(studentName);
        String encodedToken = URLEncoder.encode(rawVerificationToken, StandardCharsets.UTF_8);
        String verifyUrl = frontendBaseUrl + "/verify-email?token=" + encodedToken;

        String plainText = buildVerificationOnlyPlainText(displayName, verifyUrl);
        String html = buildVerificationOnlyHtml(displayName, verifyUrl);

        EmailDeliveryOutcome outcome = sendHtmlEmail(
                recipientEmail,
                VERIFICATION_SUBJECT,
                plainText,
                html,
                "email-verification"
        );
        if (outcome.sent()) {
            return EmailDeliveryOutcome.delivered(
                    "Verification link sent to " + recipientEmail + ". Please check your inbox or spam folder."
            );
        }
        return outcome;
    }

    public EmailDeliveryOutcome sendPasswordResetEmail(
            String recipientEmail,
            String fullName,
            String rawResetToken
    ) {
        EmailDeliveryOutcome readinessError = checkMailSenderReadiness();
        if (readinessError != null) {
            return readinessError;
        }

        String displayName = normalizeName(fullName);
        String encodedToken = URLEncoder.encode(rawResetToken, StandardCharsets.UTF_8);
        String resetUrl = frontendBaseUrl + "/reset-password?token=" + encodedToken;

        String plainText = buildResetPlainText(displayName, resetUrl);
        String html = buildResetHtml(displayName, resetUrl);

        return sendHtmlEmail(recipientEmail, RESET_SUBJECT, plainText, html, "password-reset");
    }

    private EmailDeliveryOutcome checkMailSenderReadiness() {
        if (!mailEnabled) {
            return EmailDeliveryOutcome.notConfigured(
                    "Email delivery is currently disabled on the server. Contact your administrator to enable SMTP."
            );
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.info("JavaMailSender bean not configured; skipping email dispatch");
            return EmailDeliveryOutcome.notConfigured(
                    "Email delivery could not run because the SMTP mail service is not configured."
            );
        }
        if (sender instanceof JavaMailSenderImpl impl) {
            boolean hasUser = impl.getUsername() != null && !impl.getUsername().isBlank();
            boolean hasPassword = impl.getPassword() != null && !impl.getPassword().isBlank();
            if (!hasUser || !hasPassword) {
                log.info("SMTP credentials (MAIL_USERNAME / MAIL_PASSWORD) not configured; skipping email dispatch");
                return EmailDeliveryOutcome.notConfigured(
                        "Email could not be delivered because SMTP credentials (MAIL_USERNAME / MAIL_PASSWORD) are not configured on the server."
                );
            }
        }
        return null;
    }

    private EmailDeliveryOutcome sendHtmlEmail(
            String to,
            String subject,
            String plainText,
            String htmlBody,
            String category
    ) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return EmailDeliveryOutcome.notConfigured(
                    "Email delivery could not run because the SMTP mail service is not configured."
            );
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
            return EmailDeliveryOutcome.delivered("Email sent successfully to " + to + ".");
        } catch (MailAuthenticationException ex) {
            log.warn("SMTP authentication failed for {} email: {}", category, ex.getMessage());
            return EmailDeliveryOutcome.failed(
                    "Email could not be delivered because the CampusPulse SMTP server rejected authentication. Please notify an administrator."
            );
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.warn("Failed to deliver {} email: {}", category, ex.getMessage());
            return EmailDeliveryOutcome.failed(
                    "We could not deliver the email to " + to
                            + ". Please verify the address is typed correctly and can receive external mail, then try again."
            );
        }
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            return "Student";
        }
        return name.trim();
    }

    private String buildWelcomeAndVerificationPlainText(String studentName, String verifyUrl, String loginUrl) {
        return """
                Hello %s,

                Welcome to CampusPulse AI!

                Your student account has been created. Before your email address is treated as verified, please confirm ownership by clicking the secure verification link below (expires in %d hours):
                %s

                Once verified, you can sign in to submit campus issues, track resolution progress, and receive real-time updates:
                %s

                Best regards,
                CampusPulse AI Team
                """.formatted(studentName, verificationExpirationHours, verifyUrl, loginUrl);
    }

    private String buildWelcomeAndVerificationHtml(String studentName, String verifyUrl, String loginUrl) {
        String safeName = HtmlUtils.htmlEscape(studentName);
        String safeVerifyUrl = HtmlUtils.htmlEscape(verifyUrl);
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
                      Your student account has been created. Before your email address is marked as verified, please confirm that you own this email address using the secure link below (valid for <strong>%d hours</strong>).
                    </p>
                    <div style="margin:24px 0;">
                      <a href="%s" style="display:inline-block;background-color:#2563eb;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:12px 22px;border-radius:12px;">
                        Verify Email Address
                      </a>
                    </div>
                    <p style="margin:0 0 14px;font-size:12px;line-height:1.5;color:#64748b;word-break:break-all;">
                      If the button does not work, copy and paste this verification link:<br/>
                      %s
                    </p>
                    <p style="margin:0 0 14px;font-size:13px;line-height:1.6;color:#64748b;">
                      Sign in portal: <a href="%s" style="color:#2563eb;">%s</a>
                    </p>
                    <p style="margin:0;font-size:13px;line-height:1.6;color:#64748b;">
                      Best regards,<br/>
                      <strong>CampusPulse AI Team</strong>
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, verificationExpirationHours, safeVerifyUrl, safeVerifyUrl, safeLoginUrl, safeLoginUrl);
    }

    private String buildVerificationOnlyPlainText(String studentName, String verifyUrl) {
        return """
                Hello %s,

                Please verify your email address for CampusPulse AI by clicking the secure link below (expires in %d hours):
                %s

                If you did not create an account on CampusPulse AI, you can safely ignore this email.

                Best regards,
                CampusPulse AI Team
                """.formatted(studentName, verificationExpirationHours, verifyUrl);
    }

    private String buildVerificationOnlyHtml(String studentName, String verifyUrl) {
        String safeName = HtmlUtils.htmlEscape(studentName);
        String safeVerifyUrl = HtmlUtils.htmlEscape(verifyUrl);
        return """
                <!DOCTYPE html>
                <html lang="en">
                <body style="margin:0;padding:0;background-color:#f5f7fb;font-family:'DM Sans',Arial,sans-serif;color:#152543;">
                  <div style="max-width:560px;margin:32px auto;background:#ffffff;border-radius:20px;border:1px solid #e2e8f0;padding:32px;">
                    <div style="margin-bottom:20px;">
                      <span style="display:inline-block;padding:4px 10px;border-radius:999px;background:#eff6ff;color:#2563eb;font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;">CampusPulse AI</span>
                    </div>
                    <h1 style="margin:0 0 12px;font-size:22px;color:#152543;">Verify your email address</h1>
                    <p style="margin:0 0 14px;font-size:15px;line-height:1.6;">Hello %s,</p>
                    <p style="margin:0 0 14px;font-size:14px;line-height:1.6;color:#475569;">
                      Click the button below to confirm ownership of your email address. This single-use link expires in <strong>%d hours</strong>.
                    </p>
                    <div style="margin:24px 0;">
                      <a href="%s" style="display:inline-block;background-color:#2563eb;color:#ffffff;text-decoration:none;font-weight:700;font-size:14px;padding:12px 22px;border-radius:12px;">
                        Verify Email Address
                      </a>
                    </div>
                    <p style="margin:0 0 14px;font-size:12px;line-height:1.5;color:#64748b;word-break:break-all;">
                      If the button does not work, copy and paste this link:<br/>
                      %s
                    </p>
                    <p style="margin:0;font-size:12px;line-height:1.6;color:#94a3b8;">
                      If you did not request this verification, you can safely ignore this message.
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, verificationExpirationHours, safeVerifyUrl, safeVerifyUrl);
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
