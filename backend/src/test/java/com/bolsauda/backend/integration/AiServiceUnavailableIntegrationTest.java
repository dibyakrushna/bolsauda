package com.bolsauda.backend.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.repository.UserRepository;
import com.bolsauda.backend.security.JwtService;
import java.io.IOException;
import java.net.ServerSocket;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration test verifying 503 Service Unavailable handling when the Python AI service is unreachable.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bolsauda_ai_unavailable_it;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "bolsauda.jwt.secret=bolsauda-integration-test-secret-key-32bytes",
        "bolsauda.jwt.expiration-ms=3600000"
})
class AiServiceUnavailableIntegrationTest {

    private static final int UNUSED_PORT = findUnusedPort();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @DynamicPropertySource
    static void registerUnavailableAiUrl(DynamicPropertyRegistry registry) {
        registry.add("ai.service.base-url", () -> "http://127.0.0.1:" + UNUSED_PORT);
        registry.add("ai.service.connect-timeout-ms", () -> 500);
        registry.add("ai.service.response-timeout-ms", () -> 500);
    }

    @Test
    void returnsServiceUnavailableWhenPythonAiServiceIsDownWithoutExposingUrl() throws Exception {
        User user = new User();
        user.setEmail("unavailable.test@bolsauda.in");
        user.setFullName("Unavailable Test User");
        user.setPassword("hashed-password");
        user.setActive(true);
        user = userRepository.save(user);

        String token = "Bearer " + jwtService.generateToken(user.getId(), user.getEmail());

        mockMvc.perform(post("/api/ai/quotations/extract-text")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quotationText\":\"50 bags cement\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(content().string(not(containsString("127.0.0.1"))))
                .andExpect(content().string(not(containsString(String.valueOf(UNUSED_PORT)))));
    }

    private static int findUnusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to allocate unused port for test", ex);
        }
    }
}
