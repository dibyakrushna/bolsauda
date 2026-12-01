package com.bolsauda.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class RootDotEnvEnvironmentPostProcessorTest {

    @TempDir
    Path tempDir;

    @Test
    void findsEnvFileInParentDirectory() throws IOException {
        Path rootEnv = Files.writeString(tempDir.resolve(".env"), "AI_SERVICE_URL=http://localhost:8000\n");
        Path nestedDir = Files.createDirectories(tempDir.resolve("backend"));

        Path found = RootDotEnvEnvironmentPostProcessor.findEnvFile(nestedDir);

        assertEquals(rootEnv, found);
    }

    @Test
    void parsesEnvFileIgnoringCommentsAndStrippingQuotes() throws IOException {
        Path envFile = Files.writeString(tempDir.resolve(".env"), """
                # Comment line
                SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5433/bolsauda"
                export AI_SERVICE_URL='http://localhost:8000'
                GEMINI_API_KEY=
                """);

        Map<String, Object> parsed = RootDotEnvEnvironmentPostProcessor.parseEnvFile(envFile);

        assertEquals("jdbc:postgresql://localhost:5433/bolsauda", parsed.get("SPRING_DATASOURCE_URL"));
        assertEquals("http://localhost:8000", parsed.get("AI_SERVICE_URL"));
        assertEquals("", parsed.get("GEMINI_API_KEY"));
    }

    @Test
    void higherPrecedencePropertySourcesOverrideRootDotEnv() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource(
                "systemEnvironment",
                Map.of("AI_SERVICE_URL", "http://ai-service:8000")));

        RootDotEnvEnvironmentPostProcessor processor = new RootDotEnvEnvironmentPostProcessor();
        processor.postProcessEnvironment(env, new SpringApplication());

        assertEquals("http://ai-service:8000", env.getProperty("AI_SERVICE_URL"));
        assertNotNull(env.getProperty("SPRING_DATASOURCE_URL"));
    }

    @Test
    void returnsNullWhenEnvFileIsAbsentWithinParentLimit() throws IOException {
        Path deepDir = Files.createDirectories(tempDir.resolve("a/b/c/d/e"));
        assertNull(RootDotEnvEnvironmentPostProcessor.findEnvFile(deepDir));
    }
}
