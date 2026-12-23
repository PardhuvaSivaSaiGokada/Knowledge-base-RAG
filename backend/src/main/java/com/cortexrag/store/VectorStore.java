package com.cortexrag.store;

import com.cortexrag.model.DocumentChunk;
import com.cortexrag.model.DocumentSummary;

import java.util.List;

public interface VectorStore {
    void saveDocument(DocumentSummary summary, List<DocumentChunk> chunks);
    List<DocumentChunk> findAllChunks();
    List<DocumentChunk> findChunksByDocumentIds(List<String> documentIds);
    List<DocumentSummary> listDocuments();
    boolean deleteDocument(String documentId);
    int totalChunkCount();
}
