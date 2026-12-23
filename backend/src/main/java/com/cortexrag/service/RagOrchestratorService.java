package com.cortexrag.service;

import com.cortexrag.config.CohereProperties;
import com.cortexrag.config.RagProperties;
import com.cortexrag.model.ChatRequest;
import com.cortexrag.model.ChatResponse;
import com.cortexrag.model.DocumentChunk;
import com.cortexrag.model.DocumentSummary;
import com.cortexrag.store.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.*;

/**
 * End-to-end RAG orchestrator managing document ingestion and the hybrid retrieval + rerank + grounded chat pipeline.
 */
@Service
public class RagOrchestratorService {

    private final DocumentParserService parserService;
    private final CohereClientService cohereClient;
    private final HybridSearchService hybridSearch;
    private final VectorStore vectorStore;
    private final RagProperties ragProps;
    private final CohereProperties cohereProps;

    public RagOrchestratorService(
            DocumentParserService parserService,
            CohereClientService cohereClient,
            HybridSearchService hybridSearch,
            VectorStore vectorStore,
            RagProperties ragProps,
            CohereProperties cohereProps
    ) {
        this.parserService = parserService;
        this.cohereClient = cohereClient;
        this.hybridSearch = hybridSearch;
        this.vectorStore = vectorStore;
        this.ragProps = ragProps;
        this.cohereProps = cohereProps;
    }

    public DocumentSummary ingestDocument(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty.");
        }

        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "untitled.txt";
        String fileType = extractExtension(fileName);
        String rawText = parserService.extractText(file);

        List<String> chunkTexts = parserService.chunkText(rawText, ragProps.chunkSize(), ragProps.chunkOverlap());
        if (chunkTexts.isEmpty()) {
            throw new IllegalArgumentException("No readable text could be extracted from " + fileName);
        }

        List<List<Double>> embeddings = cohereClient.embedTexts(chunkTexts, "search_document");
        String documentId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        List<DocumentChunk> chunks = new ArrayList<>(chunkTexts.size());
        for (int i = 0; i < chunkTexts.size(); i++) {
            chunks.add(new DocumentChunk(
                    documentId + "-chunk-" + (i + 1),
                    documentId,
                    fileName,
                    i + 1,
                    chunkTexts.get(i),
                    embeddings.get(i),
                    now
            ));
        }

        DocumentSummary summary = new DocumentSummary(
                documentId,
                fileName,
                fileType,
                file.getSize(),
                chunks.size(),
                now
        );
        vectorStore.saveDocument(summary, chunks);
        return summary;
    }

    public ChatResponse query(ChatRequest request) {
        long pipelineStart = System.currentTimeMillis();

        List<DocumentChunk> corpus = vectorStore.findChunksByDocumentIds(request.documentIds());
        if (corpus.isEmpty()) {
            return new ChatResponse(
                    "Your knowledge base is currently empty. Upload a PDF, DOCX, TXT, or Markdown file using the paperclip icon below, then ask me anything about it.",
                    List.of(),
                    new ChatResponse.RetrievalTrace(
                            0, 0, 0, 0, 0,
                            0, 0, 0, System.currentTimeMillis() - pipelineStart,
                            cohereProps.embedModel(), cohereProps.rerankModel(), cohereProps.chatModel()
                    )
            );
        }

        // 1. Embed query
        long embedStart = System.currentTimeMillis();
        List<Double> queryEmbedding = cohereClient.embedTexts(List.of(request.query()), "search_query").get(0);
        long embedLatency = System.currentTimeMillis() - embedStart;

        // 2. Hybrid Retrieval (Vector + BM25 + RRF)
        HybridSearchService.HybridSearchResult hybridResult = hybridSearch.search(
                request.query(),
                queryEmbedding,
                corpus,
                ragProps.hybridTopK()
        );
        List<DocumentChunk> candidates = hybridResult.candidates();

        // 3. Cohere Rerank
        long rerankStart = System.currentTimeMillis();
        List<String> candidateTexts = candidates.stream().map(DocumentChunk::content).toList();
        List<CohereClientService.RerankResult> reranked = cohereClient.rerank(
                request.query(),
                candidateTexts,
                ragProps.rerankTopN()
        );
        long rerankLatency = System.currentTimeMillis() - rerankStart;

        List<DocumentChunk> topChunks = new ArrayList<>();
        Map<String, Double> scoreByChunkId = new LinkedHashMap<>();
        for (CohereClientService.RerankResult res : reranked) {
            if (res.index() >= 0 && res.index() < candidates.size() && res.relevanceScore() >= ragProps.minRerankScore()) {
                DocumentChunk chunk = candidates.get(res.index());
                topChunks.add(chunk);
                scoreByChunkId.put(chunk.id(), res.relevanceScore());
            }
        }

        // Fallback to top 2 reranked chunks if all scores are slightly below threshold
        if (topChunks.isEmpty() && !reranked.isEmpty()) {
            for (int i = 0; i < Math.min(2, reranked.size()); i++) {
                CohereClientService.RerankResult res = reranked.get(i);
                DocumentChunk chunk = candidates.get(res.index());
                topChunks.add(chunk);
                scoreByChunkId.put(chunk.id(), res.relevanceScore());
            }
        }

        // 4. Prepare Cohere v2 grounded documents payload
        List<Map<String, Object>> cohereDocs = new ArrayList<>();
        Map<String, DocumentChunk> chunkLookup = new HashMap<>();
        for (DocumentChunk chunk : topChunks) {
            chunkLookup.put(chunk.id(), chunk);
            cohereDocs.add(Map.of(
                    "id", chunk.id(),
                    "data", Map.of(
                            "title", chunk.fileName() + " (Chunk #" + chunk.chunkIndex() + ")",
                            "snippet", chunk.content()
                    )
            ));
        }

        // 5. Grounded Chat Generation
        long chatStart = System.currentTimeMillis();
        CohereClientService.GroundedChatResult chatResult = cohereClient.chatWithDocuments(
                request.query(),
                request.history(),
                cohereDocs
        );
        long chatLatency = System.currentTimeMillis() - chatStart;

        // 6. Map citations (preferring explicitly cited chunks, falling back to top reranked chunks)
        List<String> sourceIds = !chatResult.citedDocumentIds().isEmpty()
                ? chatResult.citedDocumentIds()
                : topChunks.stream().map(DocumentChunk::id).toList();

        List<ChatResponse.Citation> citations = new ArrayList<>();
        for (String id : sourceIds) {
            DocumentChunk chunk = chunkLookup.get(id);
            if (chunk != null) {
                citations.add(new ChatResponse.Citation(
                        chunk.id(),
                        chunk.documentId(),
                        chunk.fileName(),
                        chunk.chunkIndex(),
                        chunk.content(),
                        Math.round(scoreByChunkId.getOrDefault(chunk.id(), 0.0) * 1000.0) / 1000.0
                ));
            }
        }

        ChatResponse.RetrievalTrace trace = new ChatResponse.RetrievalTrace(
                corpus.size(),
                hybridResult.vectorMatches(),
                hybridResult.bm25Matches(),
                candidates.size(),
                topChunks.size(),
                embedLatency,
                rerankLatency,
                chatLatency,
                System.currentTimeMillis() - pipelineStart,
                cohereProps.embedModel(),
                cohereProps.rerankModel(),
                cohereProps.chatModel()
        );

        return new ChatResponse(chatResult.answer(), citations, trace);
    }

    public List<DocumentSummary> listDocuments() {
        return vectorStore.listDocuments();
    }

    public boolean deleteDocument(String documentId) {
        return vectorStore.deleteDocument(documentId);
    }

    public int totalChunks() {
        return vectorStore.totalChunkCount();
    }

    private String extractExtension(String fileName) {
        int idx = fileName.lastIndexOf('.');
        return idx > 0 ? fileName.substring(idx + 1).toUpperCase(Locale.ROOT) : "TXT";
    }
}
