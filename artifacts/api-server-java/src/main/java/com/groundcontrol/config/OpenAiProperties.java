package com.groundcontrol.config;

import org.springframework.stereotype.Component;

@Component
public class OpenAiProperties {
    private final String apiKey;

    public OpenAiProperties() {
        this.apiKey = System.getenv("OPENAI_API_KEY");
    }

    public String getApiKey() { return apiKey; }
    public boolean isConfigured() { return apiKey != null && !apiKey.isBlank(); }
}
