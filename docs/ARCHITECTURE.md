# CortexRAG — System Architecture & Deep Design

This document details the internal architecture, end-to-end data flows, retrieval algorithms, frontend state architecture, and scaling trade-offs of **CortexRAG**.

---

## 1. Architectural Goals

1. **Single-Provider Simplicity:** Uses only `COHERE_API_KEY` across the entire AI lifecycle (Embeddings, Cross-Encoder Reranking, and Citation-Grounded Generation).
2. **Production-Grade Retrieval Quality:** Avoids the pitfalls of naive vector-only RAG by combining dense semantic embeddings with sparse BM25 lexical matching, fused via Reciprocal Rank Fusion (RRF), and refined via Cohere Rerank.
3. **Full Transparency ("RAG X-Ray"):** Every response exposes exact source citations, rerank relevance scores, and per-stage latency telemetry so users can audit how an answer was constructed.
4. **Zero-Friction Local Setup with Clean Abstractions:** Persists chunks to disk via an embedded thread-safe `VectorStore`, designed so migrating to PostgreSQL (`pgvector`) or Qdrant requires implementing a single interface.

---

## 2. Document Ingestion Flow (Sequence Diagram)

When a user uploads a file—either from the **Knowledge Vault** or directly inside the **Floating RAG Chatbot**—the following pipeline executes:

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Next.js Frontend
    participant Ctrl as DocumentController
    participant Orch as RagOrchestratorService
    participant Parser as DocumentParserService
    participant Cohere as Cohere /v2/embed
    participant Store as EmbeddedPersistentVectorStore

    User->>UI: Drops PDF / DOCX / TXT / MD file
    UI->>Ctrl: POST /api/documents/upload (multipart/form-data)
    Ctrl->>Orch: ingestDocument(file)
    Orch->>Parser: extractText(file)
    Note over Parser: PDFBox 3 (PDF) · Apache POI (DOCX) · UTF-8 (TXT/MD/CSV)
    Parser-->>Orch: Normalized raw text
    Orch->>Parser: chunkText(text, size=900, overlap=180)
    Note over Parser: Splits on paragraph/sentence boundaries with overlap
    Parser-->>Orch: List<String> chunks
    Orch->>Cohere: POST /v2/embed (input_type="search_document", batch<=96)
    Cohere-->>Orch: Float embedding vectors
    Orch->>Store: saveDocument(DocumentSummary, List<DocumentChunk>)
    Store->>Store: Acquire writeLock & persist JSON snapshot
    Store-->>Orch: Saved
    Orch-->>Ctrl: DocumentSummary
    Ctrl-->>UI: 200 OK (documentId, chunkCount)
    UI-->>User: File indexed & ready for search
```

---

## 3. Hybrid RAG Query Pipeline (Flowchart)

```mermaid
flowchart TD
    Q([User Query + Optional Document Scope]) --> Embed["1. Embed Query<br/>Cohere /v2/embed (input_type='search_query')"]
    Embed --> Split{Parallel Hybrid Retrieval}

    Split -->|Dense Semantic| Vec["Cosine Similarity Search<br/>across corpus embeddings"]
    Split -->|Sparse Lexical| BM25["BM25 Scoring<br/>k1=1.5, b=0.75 (exact terms & codes)"]

    Vec --> RRF["2. Reciprocal Rank Fusion (RRF)<br/>score = Σ 1 / (60 + rank)"]
    BM25 --> RRF

    RRF --> TopK["Top-K Candidates (default: 15)"]
    TopK --> Rerank["3. Cross-Encoder Reranking<br/>Cohere /v2/rerank (rerank-v3.5)"]
    Rerank --> Filter["Filter by minRerankScore (0.15)<br/>Keep Top-N (default: 5)"]
    Filter --> Ground["4. Grounded Generation<br/>Cohere /v2/chat with native documents[]"]
    Ground --> Assemble["5. Build ChatResponse<br/>Answer + Verified Citations + RetrievalTrace"]
    Assemble --> Out([Render in Floating Glassmorphic UI])
```

### Why Hybrid Search + Rerank?
* **Vector search alone** excels at paraphrased questions (*"how do we handle downtime?"* matching *"SLA failover procedure"*), but struggles with exact identifiers (*"ERR_504_GATEWAY"* or *"Section 4.2.b"*).
* **BM25 alone** nails exact terms, but misses synonyms.
* **RRF (`1 / (60 + rank)`)** merges both ranked lists cleanly without needing fragile score normalization.
* **Cohere Rerank** inspects the full `(query, chunk)` pair jointly with a cross-encoder, dramatically improving precision in the final 4–5 chunks sent to `command-a`.

---

## 4. Frontend Component & State Flow

```mermaid
flowchart TB
    Page["HomePage (src/app/page.tsx)<br/>State: documents[], selectedDocIds[], health, isDark, chatOpen"]

    Page --> Header["Top Bar<br/>Cohere Health Pill · Light/Dark Toggle"]
    Page --> Vault["DocumentVault.tsx<br/>Drag-and-Drop Zone · Scoped Filter Cards · Delete"]
    Page --> Widget["FloatingRagWidget.tsx<br/>Bottom-Right Launcher ↔ Glass Panel ↔ Fullscreen"]

    Widget --> InlineUp["Inline Paperclip / Drop Upload<br/>Calls onUploadFile() → Refreshes Vault"]
    Widget --> MsgList["Conversation Feed"]
    MsgList --> CitePop["CitationPopover.tsx<br/>Clickable [1] Pills → Source Snippet + Rerank %"]
    MsgList --> Trace["RagTraceDrawer.tsx<br/>Hybrid Counts · Per-Stage Latency · Active Models"]
```

---

## 5. Key Design Trade-Offs & Scalability Roadmap

| Area | Current Implementation | Production Scale-Up Path |
| :--- | :--- | :--- |
| **Vector Storage** | `EmbeddedPersistentVectorStore` (in-memory + JSON persistence with `ReadWriteLock`). Zero Docker/DB friction for instant local run. | Implement `VectorStore` with **PostgreSQL + `pgvector` (HNSW index)** + PostgreSQL `tsvector` full-text search for millions of chunks. |
| **Document Ingestion** | Synchronous upload with 96-chunk Cohere batching. Ideal for typical PDFs/DOCX under 25MB. | Offload large files to an async queue (Spring `@Async` / Kafka / GCP Pub/Sub) with SSE progress updates. |
| **Multi-Tenancy & Auth** | Single workspace for frictionless demo and personal knowledge search. | Add JWT/OAuth2 authentication and filter `VectorStore` queries by `tenantId` / `aclRoles` before retrieval. |
| **Streaming Responses** | Standard JSON response returning complete answer + verified citations + full trace together. | Enable Cohere `/v2/chat` `stream: true` over Server-Sent Events (`SseEmitter` / `Flux`) to stream tokens live. |
