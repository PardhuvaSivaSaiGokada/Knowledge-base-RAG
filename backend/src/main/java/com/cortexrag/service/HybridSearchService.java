package com.cortexrag.service;

import com.cortexrag.model.DocumentChunk;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Hybrid retrieval engine combining Dense Vector Cosine Similarity and BM25 Keyword Scoring,
 * merged via Reciprocal Rank Fusion (RRF).
 */
@Service
public class HybridSearchService {

    private static final double BM25_K1 = 1.5;
    private static final double BM25_B = 0.75;
    private static final int RRF_K = 60;
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    public HybridSearchResult search(
            String query,
            List<Double> queryEmbedding,
            List<DocumentChunk> corpus,
            int topK
    ) {
        if (corpus == null || corpus.isEmpty()) {
            return new HybridSearchResult(List.of(), 0, 0);
        }

        // 1. Dense Vector Ranking (Cosine Similarity)
        List<ScoredChunk> vectorRanked = corpus.stream()
                .map(chunk -> new ScoredChunk(chunk, cosineSimilarity(queryEmbedding, chunk.embedding())))
                .filter(sc -> sc.score() > 0.0)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK * 2L)
                .toList();

        // 2. Sparse Lexical Ranking (BM25)
        List<ScoredChunk> bm25Ranked = rankWithBm25(query, corpus, topK * 2);

        // 3. Reciprocal Rank Fusion (RRF)
        Map<String, Double> rrfScores = new HashMap<>();
        Map<String, DocumentChunk> chunkById = new HashMap<>();

        for (int i = 0; i < vectorRanked.size(); i++) {
            DocumentChunk c = vectorRanked.get(i).chunk();
            chunkById.put(c.id(), c);
            rrfScores.merge(c.id(), 1.0 / (RRF_K + i + 1), Double::sum);
        }

        for (int i = 0; i < bm25Ranked.size(); i++) {
            DocumentChunk c = bm25Ranked.get(i).chunk();
            chunkById.put(c.id(), c);
            rrfScores.merge(c.id(), 1.0 / (RRF_K + i + 1), Double::sum);
        }

        List<DocumentChunk> fused = rrfScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(topK)
                .map(entry -> chunkById.get(entry.getKey()))
                .toList();

        return new HybridSearchResult(fused, vectorRanked.size(), bm25Ranked.size());
    }

    public double cosineSimilarity(List<Double> a, List<Double> b) {
        if (a == null || b == null || a.isEmpty() || a.size() != b.size()) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.size(); i++) {
            double va = a.get(i);
            double vb = b.get(i);
            dot += va * vb;
            normA += va * va;
            normB += vb * vb;
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private List<ScoredChunk> rankWithBm25(String query, List<DocumentChunk> corpus, int limit) {
        List<String> queryTerms = tokenize(query);
        if (queryTerms.isEmpty()) {
            return List.of();
        }

        int totalDocs = corpus.size();
        Map<String, Integer> docFreq = new HashMap<>();
        List<List<String>> tokenizedDocs = new ArrayList<>(totalDocs);
        double totalLength = 0.0;

        for (DocumentChunk chunk : corpus) {
            List<String> tokens = tokenize(chunk.content());
            tokenizedDocs.add(tokens);
            totalLength += tokens.size();
            Set<String> uniqueTokens = new HashSet<>(tokens);
            for (String token : uniqueTokens) {
                docFreq.merge(token, 1, Integer::sum);
            }
        }

        double avgDocLen = totalLength / Math.max(1, totalDocs);
        List<ScoredChunk> scored = new ArrayList<>();

        for (int i = 0; i < totalDocs; i++) {
            List<String> docTokens = tokenizedDocs.get(i);
            int docLen = docTokens.size();
            if (docLen == 0) {
                continue;
            }

            Map<String, Integer> termFreq = new HashMap<>();
            for (String t : docTokens) {
                termFreq.merge(t, 1, Integer::sum);
            }

            double score = 0.0;
            for (String term : queryTerms) {
                int tf = termFreq.getOrDefault(term, 0);
                if (tf == 0) {
                    continue;
                }
                int df = docFreq.getOrDefault(term, 0);
                double idf = Math.log(((totalDocs - df + 0.5) / (df + 0.5)) + 1.0);
                double numerator = tf * (BM25_K1 + 1.0);
                double denominator = tf + BM25_K1 * (1.0 - BM25_B + BM25_B * (docLen / avgDocLen));
                score += idf * (numerator / denominator);
            }

            if (score > 0.0) {
                scored.add(new ScoredChunk(corpus.get(i), score));
            }
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(limit)
                .toList();
    }

    private List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(NON_ALNUM.split(text.toLowerCase(Locale.ROOT)))
                .filter(token -> token.length() > 1)
                .toList();
    }

    private record ScoredChunk(DocumentChunk chunk, double score) {}
    public record HybridSearchResult(List<DocumentChunk> candidates, int vectorMatches, int bm25Matches) {}
}
