package com.bolsauda.backend.config;

import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** HTTP client configuration for communicating with the FastAPI AI service. */
@Configuration
@EnableConfigurationProperties(AiServiceProperties.class)
public class RestClientConfig {

    @Bean
    public RestClient aiServiceRestClient(AiServiceProperties properties) {
        if (properties.getBaseUrl() == null || properties.getBaseUrl().isBlank()) {
            throw new IllegalStateException("ai.service.base-url must be configured");
        }

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getResponseTimeoutMs()));

        return RestClient.builder()
                .baseUrl(properties.getBaseUrl().trim())
                .requestFactory(requestFactory)
                .build();
    }
}
