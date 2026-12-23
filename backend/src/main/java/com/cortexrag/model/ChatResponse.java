package com.cortexrag.model;

import java.util.List;

public record ChatResponse(
        String answer,
        List<Citation> citations,
        RetrievalTrace trace
) {
    public record Citation(
            String chunkId,
            String documentId,
            String fileName,
            int chunkIndex,
            String snippet,
            double rerankScore
    ) {}

    public record RetrievalTrace(
            int totalChunksScanned,
            int vectorMatches,
            int bm25Matches,
            int hybridFusedCount,
            int rerankedCount,
            long embedLatencyMs,
            long rerankLatencyMs,
            long chatLatencyMs,
            long totalLatencyMs,
            String embedModel,
            String rerankModel,
            String chatModel
    ) {}
}
