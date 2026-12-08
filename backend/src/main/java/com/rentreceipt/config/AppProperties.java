package com.rentreceipt.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String publicBaseUrl, String encryptionKey, Admin admin, Hf hf) {

    public record Admin(String username, String password) {}

    public record Hf(String apiKey, String baseUrl, String textModel, String visionModel, int timeoutSeconds) {
        public boolean enabled() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
