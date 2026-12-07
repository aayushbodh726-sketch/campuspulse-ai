package com.campuspulse.controller;

import com.campuspulse.dto.HealthResponse;
import com.campuspulse.repository.RevokedTokenRepository;
import com.campuspulse.security.CustomUserDetailsService;
import com.campuspulse.security.JwtAuthenticationFilter;
import com.campuspulse.security.JwtService;
import com.campuspulse.security.RateLimitFilter;
import com.campuspulse.security.RestAccessDeniedHandler;
import com.campuspulse.security.RestAuthenticationEntryPoint;
import com.campuspulse.security.SecurityConfig;
import com.campuspulse.service.HealthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RateLimitFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthService healthService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @MockitoBean
    private RevokedTokenRepository revokedTokenRepository;

    @Test
    void healthEndpointReturnsUpWithoutAuthentication() throws Exception {
        when(healthService.checkHealth()).thenReturn(
                new HealthResponse("UP", "campuspulse-ai-backend", "1.0.0", "UP", Instant.now())
        );

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"))
                .andExpect(jsonPath("$.service").value("campuspulse-ai-backend"));
    }

    @Test
    void protectedEndpointsReturnUnauthorizedWithoutToken() throws Exception {
        mockMvc.perform(get("/api/tickets"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
