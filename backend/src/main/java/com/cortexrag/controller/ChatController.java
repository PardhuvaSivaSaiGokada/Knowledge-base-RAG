package com.cortexrag.controller;

import com.cortexrag.model.ChatRequest;
import com.cortexrag.model.ChatResponse;
import com.cortexrag.service.RagOrchestratorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final RagOrchestratorService ragOrchestrator;

    public ChatController(RagOrchestratorService ragOrchestrator) {
        this.ragOrchestrator = ragOrchestrator;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(ragOrchestrator.query(request));
    }
}
