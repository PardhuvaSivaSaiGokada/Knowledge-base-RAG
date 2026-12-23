package com.cortexrag.store;

import com.cortexrag.config.RagProperties;
import com.cortexrag.model.DocumentChunk;
import com.cortexrag.model.DocumentSummary;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe, zero-dependency embedded vector store persisted to JSON on disk.
 * Can be swapped for pgvector / Qdrant by implementing the {@link VectorStore} interface.
 */
@Repository
public class EmbeddedPersistentVectorStore implements VectorStore {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedPersistentVectorStore.class);

    private final RagProperties ragProperties;
    private final ObjectMapper objectMapper;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    private final Map<String, DocumentSummary> documents = new ConcurrentHashMap<>();
    private final Map<String, List<DocumentChunk>> chunksByDoc = new ConcurrentHashMap<>();

    public EmbeddedPersistentVectorStore(RagProperties ragProperties) {
        this.ragProperties = ragProperties;
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @PostConstruct
    public void loadFromDisk() {
        Path path = Path.of(ragProperties.storagePath());
        if (!Files.exists(path)) {
            log.info("No existing vector store file at {}. Starting fresh.", path.toAbsolutePath());
            return;
        }
        lock.writeLock().lock();
        try {
            StoreSnapshot snapshot = objectMapper.readValue(path.toFile(), StoreSnapshot.class);
            if (snapshot.documents() != null) {
                snapshot.documents().forEach(doc -> documents.put(doc.documentId(), doc));
            }
            if (snapshot.chunks() != null) {
                for (DocumentChunk chunk : snapshot.chunks()) {
                    chunksByDoc.computeIfAbsent(chunk.documentId(), k -> new ArrayList<>()).add(chunk);
                }
            }
            log.info("Loaded {} documents and {} chunks from {}", documents.size(), totalChunkCount(), path);
        } catch (IOException e) {
            log.warn("Failed to load vector store from {}: {}", path, e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void saveDocument(DocumentSummary summary, List<DocumentChunk> chunks) {
        lock.writeLock().lock();
        try {
            documents.put(summary.documentId(), summary);
            chunksByDoc.put(summary.documentId(), new ArrayList<>(chunks));
            persistToDisk();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<DocumentChunk> findAllChunks() {
        lock.readLock().lock();
        try {
            List<DocumentChunk> all = new ArrayList<>();
            chunksByDoc.values().forEach(all::addAll);
            return all;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<DocumentChunk> findChunksByDocumentIds(List<String> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) {
            return findAllChunks();
        }
        lock.readLock().lock();
        try {
            List<DocumentChunk> filtered = new ArrayList<>();
            for (String docId : documentIds) {
                List<DocumentChunk> docChunks = chunksByDoc.get(docId);
                if (docChunks != null) {
                    filtered.addAll(docChunks);
                }
            }
            return filtered;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<DocumentSummary> listDocuments() {
        lock.readLock().lock();
        try {
            return documents.values().stream()
                    .sorted(Comparator.comparing(DocumentSummary::indexedAt).reversed())
                    .toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean deleteDocument(String documentId) {
        lock.writeLock().lock();
        try {
            DocumentSummary removed = documents.remove(documentId);
            chunksByDoc.remove(documentId);
            if (removed != null) {
                persistToDisk();
                return true;
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public int totalChunkCount() {
        lock.readLock().lock();
        try {
            return chunksByDoc.values().stream().mapToInt(List::size).sum();
        } finally {
            lock.readLock().unlock();
        }
    }

    private void persistToDisk() {
        Path path = Path.of(ragProperties.storagePath());
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            List<DocumentChunk> allChunks = new ArrayList<>();
            chunksByDoc.values().forEach(allChunks::addAll);
            StoreSnapshot snapshot = new StoreSnapshot(new ArrayList<>(documents.values()), allChunks);
            objectMapper.writeValue(path.toFile(), snapshot);
        } catch (IOException e) {
            log.error("Failed to persist vector store to {}: {}", path, e.getMessage());
        }
    }

    private record StoreSnapshot(List<DocumentSummary> documents, List<DocumentChunk> chunks) {}
}
