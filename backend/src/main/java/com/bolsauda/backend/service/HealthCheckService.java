package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.HealthStatusResponse;
import com.bolsauda.backend.dto.HealthStatusResponse.ComponentHealth;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/** Verifies connectivity to PostgreSQL and the FastAPI AI service. */
@Service
public class HealthCheckService {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final DataSource dataSource;
    private final RestClient aiServiceRestClient;

    public HealthCheckService(DataSource dataSource, RestClient aiServiceRestClient) {
        this.dataSource = dataSource;
        this.aiServiceRestClient = aiServiceRestClient;
    }

    public HealthStatusResponse checkHealth() {
        Map<String, ComponentHealth> dependencies = new LinkedHashMap<>();
        ComponentHealth database = checkDatabase();
        ComponentHealth aiService = checkAiService();

        dependencies.put("database", database);
        dependencies.put("aiService", aiService);

        boolean allUp = UP.equals(database.status()) && UP.equals(aiService.status());
        String overallStatus = allUp ? UP : "DEGRADED";

        return new HealthStatusResponse(overallStatus, "backend", Instant.now(), dependencies);
    }

    private ComponentHealth checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                return new ComponentHealth(UP, "PostgreSQL reachable");
            }
            return new ComponentHealth(DOWN, "PostgreSQL connection validation failed");
        } catch (Exception ex) {
            return new ComponentHealth(DOWN, ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private ComponentHealth checkAiService() {
        try {
            Map<String, Object> body = aiServiceRestClient
                    .get()
                    .uri("/health")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            Object status = body != null ? body.get("status") : null;
            if (UP.equals(status)) {
                return new ComponentHealth(UP, "FastAPI ai-service reachable");
            }
            return new ComponentHealth(DOWN, "Unexpected ai-service status: " + status);
        } catch (Exception ex) {
            return new ComponentHealth(DOWN, ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }
}
