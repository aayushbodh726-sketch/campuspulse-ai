package com.campuspulse.service;

import com.campuspulse.dto.AuthResponse;
import com.campuspulse.dto.LoginRequest;
import com.campuspulse.dto.RegisterRequest;
import com.campuspulse.dto.UserProfileResponse;
import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.RevokedToken;
import com.campuspulse.entity.UserRole;
import com.campuspulse.exception.ConflictException;
import com.campuspulse.exception.ResourceNotFoundException;
import com.campuspulse.mapper.UserMapper;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.security.JwtService;
import com.campuspulse.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AppUserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    public AuthService(
            AppUserRepository userRepository,
            RevokedTokenRepository revokedTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        // Public self-registration always assigns STUDENT role to prevent privilege escalation
        AppUser user = new AppUser(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                UserRole.STUDENT,
                null
        );
        AppUser savedUser = userRepository.save(user);

        UserPrincipal principal = new UserPrincipal(savedUser);
        JwtService.GeneratedToken token = jwtService.generateToken(principal);

        return new AuthResponse(
                token.token(),
                "Bearer",
                token.expiresAt(),
                userMapper.toProfileResponse(savedUser)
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
}
