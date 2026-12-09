package com.campuspulse.service;

import com.campuspulse.dto.AuthResponse;
import com.campuspulse.dto.EmailDeliveryOutcome;
import com.campuspulse.dto.ForgotPasswordRequest;
import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.MessageResponse;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.dto.ResendVerificationRequest;
import com.campuspulse.dto.ResetPasswordRequest;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.dto.VerifyEmailRequest;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.EmailVerificationToken;
import com.campuspulse.entity.PasswordResetToken;
import com.campuspulse.entity.RevokedToken;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.BusinessRuleException;
import com.campuspulse.exception.ConflictException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.UserMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.EmailVerificationTokenRepository;
import com.campuspulse.repository.PasswordResetTokenRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.security.JwtService;
import com.campuspulse.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String FORGOT_PASSWORD_GENERIC_MESSAGE =
            "If an account exists with this email address, you will receive a password reset link shortly.";
    private static final String RESEND_VERIFICATION_GENERIC_MESSAGE =
            "If an unverified account exists with this email address, a new verification link has been sent.";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_TOKEN_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final AppUserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final EmailService emailService;
    private final TransactionTemplate transactionTemplate;
    private final long resetTokenExpirationMinutes;
    private final long verificationExpirationHours;

    public AuthService(
            AppUserRepository userRepository,
            RevokedTokenRepository revokedTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserMapper userMapper,
            EmailService emailService,
            PlatformTransactionManager transactionManager,
            @Value("${app.auth.reset-token-expiration-minutes:30}") long resetTokenExpirationMinutes,
            @Value("${app.auth.email-verification-expiration-hours:24}") long verificationExpirationHours
    ) {
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.emailService = emailService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.resetTokenExpirationMinutes = Math.max(15L, Math.min(30L, resetTokenExpirationMinutes));
        this.verificationExpirationHours = Math.max(1L, Math.min(72L, verificationExpirationHours));
    }

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String trimmedFullName = request.fullName().trim();

        RegistrationOutcome persisted = transactionTemplate.execute(status -> {
            if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                throw new ConflictException("An account with this email already exists");
            }

            // Public self-registration always assigns STUDENT role and starts unverified until email ownership is proven
            AppUser user = new AppUser(
                    trimmedFullName,
                    normalizedEmail,
                    passwordEncoder.encode(request.password()),
                    UserRole.STUDENT,
                    null
            );
            user.setEmailVerified(false);
            AppUser savedUser = userRepository.save(user);

            String rawVerificationToken = generateSecureToken();
            Instant expiresAt = Instant.now().plus(verificationExpirationHours, ChronoUnit.HOURS);
            emailVerificationTokenRepository.save(
                    new EmailVerificationToken(savedUser, sha256Hex(rawVerificationToken), expiresAt)
            );

            return new RegistrationOutcome(savedUser, rawVerificationToken);
        });

        if (persisted == null) {
            throw new IllegalStateException("Registration persistence returned empty result");
        }

        AppUser savedUser = persisted.user();
        EmailDeliveryOutcome delivery = emailService.sendRegistrationWelcomeAndVerification(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFullName(),
                persisted.rawVerificationToken()
        );

        UserPrincipal principal = new UserPrincipal(savedUser);
        JwtService.GeneratedToken token = jwtService.generateToken(principal);

        return new AuthResponse(
                token.token(),
                "Bearer",
                token.expiresAt(),
                userMapper.toProfileResponse(savedUser),
                delivery
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        AppUser user = userRepository.findByEmailWithDepartment(principal.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        JwtService.GeneratedToken token = jwtService.generateToken(principal);

        return new AuthResponse(
                token.token(),
                "Bearer",
                token.expiresAt(),
                userMapper.toProfileResponse(user)
        );
    }

    @Transactional
    public MessageResponse verifyEmail(VerifyEmailRequest request) {
        String rawToken = request.token().trim();
        if (rawToken.isEmpty()) {
            throw new BusinessRuleException("Email verification link is invalid or incomplete.");
        }

        String tokenHash = sha256Hex(rawToken);
        EmailVerificationToken verificationToken = emailVerificationTokenRepository
                .findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new BusinessRuleException(
                        "This email verification link is invalid or has expired. Please request a new verification email."
                ));

        if (verificationToken.isUsed()) {
            throw new BusinessRuleException(
                    "This email verification link has already been used."
            );
        }

        Instant now = Instant.now();
        if (verificationToken.isExpired(now)) {
            throw new BusinessRuleException(
                    "This email verification link has expired. Please request a new verification email."
            );
        }

        AppUser user = verificationToken.getUser();
        if (!user.isActive()) {
            throw new BusinessRuleException("This account is currently inactive.");
        }

        user.markEmailVerified(now);
        userRepository.save(user);

        verificationToken.markUsed(now);
        emailVerificationTokenRepository.save(verificationToken);
        emailVerificationTokenRepository.invalidateAllActiveForUser(user.getId(), now);

        return new MessageResponse(
                "Your email address (" + user.getEmail() + ") has been verified! You now have full verified access to CampusPulse AI."
        );
    }

    public MessageResponse resendVerification(UserPrincipal principal, ResendVerificationRequest request) {
        if (principal != null) {
            TokenDispatchTarget target = transactionTemplate.execute(status -> {
                AppUser user = userRepository.findById(principal.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
                if (user.isEmailVerified()) {
                    return new TokenDispatchTarget(user.getEmail(), user.getFullName(), null, true);
                }
                Instant now = Instant.now();
                emailVerificationTokenRepository.invalidateAllActiveForUser(user.getId(), now);
                emailVerificationTokenRepository.deleteExpiredTokens(now);

                String rawToken = generateSecureToken();
                Instant expiresAt = now.plus(verificationExpirationHours, ChronoUnit.HOURS);
                emailVerificationTokenRepository.save(
                        new EmailVerificationToken(user, sha256Hex(rawToken), expiresAt)
                );
                return new TokenDispatchTarget(user.getEmail(), user.getFullName(), rawToken, false);
            });

            if (target == null) {
                throw new IllegalStateException("Unable to prepare verification email.");
            }
            if (target.alreadyVerified()) {
                return new MessageResponse(
                        "Your email address is already verified.",
                        EmailDeliveryOutcome.delivered("Your email address is already verified.")
                );
            }

            EmailDeliveryOutcome delivery = emailService.sendEmailVerification(
                    target.email(),
                    target.fullName(),
                    target.rawToken()
            );
            return new MessageResponse(delivery.message(), delivery);
        }

        String rawEmail = request != null && request.email() != null ? request.email().trim() : "";
        if (rawEmail.isEmpty()) {
            throw new BusinessRuleException("Please enter your registered email address.");
        }
        String normalizedEmail = rawEmail.toLowerCase(Locale.ROOT);

        TokenDispatchTarget target = transactionTemplate.execute(status ->
                userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .filter(AppUser::isActive)
                        .filter(user -> !user.isEmailVerified())
                        .map(user -> {
                            Instant now = Instant.now();
                            emailVerificationTokenRepository.invalidateAllActiveForUser(user.getId(), now);
                            emailVerificationTokenRepository.deleteExpiredTokens(now);

                            String rawToken = generateSecureToken();
                            Instant expiresAt = now.plus(verificationExpirationHours, ChronoUnit.HOURS);
                            emailVerificationTokenRepository.save(
                                    new EmailVerificationToken(user, sha256Hex(rawToken), expiresAt)
                            );
                            return new TokenDispatchTarget(user.getEmail(), user.getFullName(), rawToken, false);
                        })
                        .orElse(null)
        );

        if (target != null) {
            EmailDeliveryOutcome delivery = emailService.sendEmailVerification(
                    target.email(),
                    target.fullName(),
                    target.rawToken()
            );
            if (!delivery.sent()) {
                return new MessageResponse(delivery.message(), delivery);
            }
        }

        return new MessageResponse(
                RESEND_VERIFICATION_GENERIC_MESSAGE,
                EmailDeliveryOutcome.delivered(RESEND_VERIFICATION_GENERIC_MESSAGE)
        );
    }

    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        TokenDispatchTarget target = transactionTemplate.execute(status ->
                userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .filter(AppUser::isActive)
                        .map(user -> {
                            Instant now = Instant.now();
                            passwordResetTokenRepository.invalidateAllActiveForUser(user.getId(), now);
                            passwordResetTokenRepository.deleteExpiredTokens(now);

                            String rawToken = generateSecureToken();
                            String tokenHash = sha256Hex(rawToken);
                            Instant expiresAt = now.plus(resetTokenExpirationMinutes, ChronoUnit.MINUTES);

                            passwordResetTokenRepository.save(new PasswordResetToken(user, tokenHash, expiresAt));
                            return new TokenDispatchTarget(user.getEmail(), user.getFullName(), rawToken, false);
                        })
                        .orElse(null)
        );

        if (target != null) {
            EmailDeliveryOutcome delivery = emailService.sendPasswordResetEmail(
                    target.email(),
                    target.fullName(),
                    target.rawToken()
            );
            if (!delivery.sent()) {
                return new MessageResponse(delivery.message(), delivery);
            }
        }

        return new MessageResponse(
                FORGOT_PASSWORD_GENERIC_MESSAGE,
                EmailDeliveryOutcome.delivered(FORGOT_PASSWORD_GENERIC_MESSAGE)
        );
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleException("New password and confirmation password do not match.");
        }

        String rawToken = request.token().trim();
        if (rawToken.isEmpty()) {
            throw new BusinessRuleException("Password reset link is invalid or incomplete.");
        }

        String tokenHash = sha256Hex(rawToken);
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashWithUser(tokenHash)
                .orElseThrow(() -> new BusinessRuleException(
                        "This password reset link is invalid or has expired. Please request a new one."
                ));

        if (resetToken.isUsed()) {
            throw new BusinessRuleException(
                    "This password reset link has already been used. Please request a new one."
            );
        }

        Instant now = Instant.now();
        if (resetToken.isExpired(now)) {
            throw new BusinessRuleException(
                    "This password reset link has expired. Please request a new one."
            );
        }

        AppUser user = resetToken.getUser();
        if (!user.isActive()) {
            throw new BusinessRuleException("This account is currently inactive.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);

        resetToken.markUsed(now);
        passwordResetTokenRepository.save(resetToken);
        passwordResetTokenRepository.invalidateAllActiveForUser(user.getId(), now);

        return new MessageResponse(
                "Your password has been reset successfully. You can now sign in with your new password."
        );
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile(UserPrincipal principal) {
        AppUser user = userRepository.findByEmailWithDepartment(principal.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        return userMapper.toProfileResponse(user);
    }

    @Transactional
    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return;
        }

        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            return;
        }

        try {
            Claims claims = jwtService.parseAndValidate(token);
            String jti = claims.getId();
            Instant expiresAt = claims.getExpiration() != null
                    ? claims.getExpiration().toInstant()
                    : Instant.now().plusSeconds(3600);

            if (jti != null && !revokedTokenRepository.existsByTokenJti(jti)) {
                revokedTokenRepository.save(new RevokedToken(jti, expiresAt));
            }
            revokedTokenRepository.deleteExpiredTokens(Instant.now());
        } catch (JwtException | IllegalArgumentException ignored) {
            // Already invalid/expired token requires no further revocation
        }
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return URL_TOKEN_ENCODER.encodeToString(bytes);
    }

    public static String sha256Hex(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 digest algorithm unavailable", ex);
        }
    }

    private record RegistrationOutcome(AppUser user, String rawVerificationToken) {
    }

    private record TokenDispatchTarget(String email, String fullName, String rawToken, boolean alreadyVerified) {
    }
}
