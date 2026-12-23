package com.cortexrag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cohere")
public record CohereProperties(
        String apiKey,
        String baseUrl,
        String chatModel,
        String embedModel,
        String rerankModel
) {
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
