package com.cortexrag.controller;

import com.cortexrag.model.DocumentSummary;
import com.cortexrag.service.RagOrchestratorService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final RagOrchestratorService ragOrchestrator;

    public DocumentController(RagOrchestratorService ragOrchestrator) {
        this.ragOrchestrator = ragOrchestrator;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentSummary> uploadDocument(@RequestParam("file") MultipartFile file) throws IOException {
        DocumentSummary summary = ragOrchestrator.ingestDocument(file);
        return ResponseEntity.ok(summary);
    }

    @GetMapping
    public ResponseEntity<List<DocumentSummary>> listDocuments() {
        return ResponseEntity.ok(ragOrchestrator.listDocuments());
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Map<String, Object>> deleteDocument(@PathVariable String documentId) {
        boolean deleted = ragOrchestrator.deleteDocument(documentId);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("deleted", true, "documentId", documentId));
    }
}
