package com.cortexrag.model;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record ChatRequest(
        @NotBlank(message = "Query must not be blank")
        String query,
        List<ChatHistoryMessage> history,
        List<String> documentIds
) {
    public record ChatHistoryMessage(String role, String content) {}
}
