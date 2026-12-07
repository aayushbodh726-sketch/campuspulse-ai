package com.campuspulse.service;

import com.campuspulse.dto.HealthResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;

@Service
public class HealthService {

    private static final Logger log = LoggerFactory.getLogger(HealthService.class);

    private final DataSource dataSource;
    private final String applicationName;

    public HealthService(
            DataSource dataSource,
            @Value("${spring.application.name:campuspulse-ai-backend}") String applicationName
    ) {
        this.dataSource = dataSource;
        this.applicationName = applicationName;
    }

    public HealthResponse checkHealth() {
        String dbStatus = checkDatabaseConnectivity();
        String overallStatus = "UP".equals(dbStatus) ? "UP" : "DEGRADED";

        return new HealthResponse(
                overallStatus,
                applicationName,
                "1.0.0",
                dbStatus,
                Instant.now()
        );
    }

    private String checkDatabaseConnectivity() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement stmt = connection.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? "UP" : "DOWN";
        } catch (Exception ex) {
            log.warn("Database health check failed: {}", ex.getMessage());
            return "DOWN";
        }
    }
}
