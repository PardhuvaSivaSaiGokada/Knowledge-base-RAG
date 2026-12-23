package com.cortexrag.service;

import com.cortexrag.model.DocumentChunk;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HybridSearchServiceTest {

    private final HybridSearchService hybridSearch = new HybridSearchService();

    @Test
    void hybridSearchFusesVectorAndBm25Rankings() {
        DocumentChunk c1 = new DocumentChunk(
                "doc1-chunk-1", "doc1", "guide.pdf", 1,
                "Cohere Rerank improves retrieval precision by rescoring top candidate passages.",
                List.of(0.95, 0.05, 0.0), Instant.now()
        );
        DocumentChunk c2 = new DocumentChunk(
                "doc1-chunk-2", "doc1", "guide.pdf", 2,
                "Error code ERR_CONN_RESET occurs when upstream TLS handshake times out.",
                List.of(0.1, 0.9, 0.0), Instant.now()
        );
        DocumentChunk c3 = new DocumentChunk(
                "doc2-chunk-1", "doc2", "notes.md", 1,
                "Weekly standup agenda and sprint retrospective action items.",
                List.of(0.0, 0.1, 0.99), Instant.now()
        );

        HybridSearchService.HybridSearchResult result = hybridSearch.search(
                "ERR_CONN_RESET TLS handshake",
                List.of(0.12, 0.88, 0.0),
                List.of(c1, c2, c3),
                2
        );

        assertThat(result.candidates()).isNotEmpty();
        assertThat(result.candidates().get(0).id()).isEqualTo("doc1-chunk-2");
        assertThat(result.bm25Matches()).isGreaterThanOrEqualTo(1);
        assertThat(result.vectorMatches()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void cosineSimilarityComputesExactUnitMatch() {
        double sim = hybridSearch.cosineSimilarity(List.of(1.0, 0.0), List.of(1.0, 0.0));
        assertThat(sim).isEqualTo(1.0);
    }
}
