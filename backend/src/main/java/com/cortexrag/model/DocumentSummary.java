package com.cortexrag.model;

import java.time.Instant;

public record DocumentSummary(
        String documentId,
        String fileName,
        String fileType,
        long fileSizeBytes,
        int chunkCount,
        Instant indexedAt
) {}
