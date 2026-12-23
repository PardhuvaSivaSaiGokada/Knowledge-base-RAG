package com.cortexrag.model;

import java.time.Instant;
import java.util.List;

public record DocumentChunk(
        String id,
        String documentId,
        String fileName,
        int chunkIndex,
        String content,
        List<Double> embedding,
        Instant indexedAt
) {}
