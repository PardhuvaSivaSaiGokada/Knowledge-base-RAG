package com.cortexrag.controller;

import com.cortexrag.config.CohereProperties;
import com.cortexrag.service.RagOrchestratorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final CohereProperties cohereProperties;
    private final RagOrchestratorService ragOrchestrator;

    public HealthController(CohereProperties cohereProperties, RagOrchestratorService ragOrchestrator) {
        this.cohereProperties = cohereProperties;
        this.ragOrchestrator = ragOrchestrator;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "cohereConfigured", cohereProperties.isConfigured(),
                "models", Map.of(
                        "chat", cohereProperties.chatModel(),
                        "embed", cohereProperties.embedModel(),
                        "rerank", cohereProperties.rerankModel()
                ),
                "documentCount", ragOrchestrator.listDocuments().size(),
                "chunkCount", ragOrchestrator.totalChunks()
        ));
    }
}
