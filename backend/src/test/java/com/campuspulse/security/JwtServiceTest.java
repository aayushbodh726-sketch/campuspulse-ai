package com.campuspulse.security;

import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.UserRole;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "dGVzdC1qd3Qtc2VjcmV0LWZvci1qdW5pdC10ZXN0cy1vbmx5LTI1Ni1iaXRz";

    @Test
    void generatesAndParsesTokenWithExpectedClaimsAndUniqueJti() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600_000L);

        AppUser user = new AppUser("Test Student", "student@campus.edu", "hash", UserRole.STUDENT, null);
        user.setId(UUID.randomUUID());
        UserPrincipal principal = new UserPrincipal(user);

        JwtService.GeneratedToken first = jwtService.generateToken(principal);
        JwtService.GeneratedToken second = jwtService.generateToken(principal);

        assertThat(first.jti()).isNotBlank().isNotEqualTo(second.jti());

        Claims claims = jwtService.parseAndValidate(first.token());
        assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
        assertThat(claims.get("email", String.class)).isEqualTo("student@campus.edu");
        assertThat(claims.get("role", String.class)).isEqualTo("STUDENT");
    }

    @Test
    void rejectsShortJwtSecrets() {
        assertThatThrownBy(() -> new JwtService("too-short", 3600_000L))
                .isInstanceOf(IllegalStateException.class);
    }
}
