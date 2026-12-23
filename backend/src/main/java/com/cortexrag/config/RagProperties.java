package com.cortexrag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag")
public record RagProperties(
        String storagePath,
        int chunkSize,
        int chunkOverlap,
        int hybridTopK,
        int rerankTopN,
        double minRerankScore
) {}
