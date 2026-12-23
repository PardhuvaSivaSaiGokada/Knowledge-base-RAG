# CortexRAG — Hybrid Knowledge-Base Search Engine

> **Production-grade Retrieval-Augmented Generation (RAG) platform powered exclusively by Cohere v2 (`embed-v4.0`, `rerank-v3.5`, `command-a`), Spring Boot 3 (Java 21), and a glassmorphic Next.js floating AI assistant.**

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Next.js](https://img.shields.io/badge/Next.js-15-black.svg)](https://nextjs.org/)
[![Cohere v2](https://img.shields.io/badge/Cohere-v2%20Native%20RAG-39594D.svg)](https://docs.cohere.com/)

---

## Why CortexRAG?

Most demo RAG apps stop at basic cosine similarity—missing exact keywords, returning noisy chunks, and hallucinating without proof. **CortexRAG** implements an end-to-end production RAG pipeline using only a single `COHERE_API_KEY`:

* **Floating Glassmorphic AI Chatbot:** Bottom-right launcher expands into a frosted sapphire-glass panel (with fullscreen expand + Light/Dark mode) supporting **inline drag-and-drop or paperclip file uploads** right inside the conversation.
* **Multi-Format Ingestion:** Parses `.pdf` (Apache PDFBox 3), `.docx` (Apache POI), `.txt`, `.md`, `.csv`, and `.json` with sentence-aware overlapping chunking.
* **Hybrid Retrieval (Dense Vector + BM25 + RRF):** Merges semantic vector similarity (`embed-v4.0`) with lexical BM25 scoring via **Reciprocal Rank Fusion**, capturing both conceptual meaning and exact terms/error codes.
* **Cross-Encoder Precision Reranking (`rerank-v3.5`):** Re-scores hybrid candidates down to the highest-signal passages with calibrated confidence scores.
* **Verified Inline Citations + RAG X-Ray Trace:** Uses Cohere `/v2/chat` native `documents` grounding so every answer displays clickable source pills (`[1] doc.pdf · 94%`) and an expandable telemetry drawer showing chunks scanned, RRF matches, and per-stage latency.

---

## System Architecture

```mermaid
flowchart LR
    subgraph Client["Next.js 15 Glassmorphic Frontend (Port 3000)"]
        UI[Knowledge Vault Dashboard]
        Chat[Floating RAG Chatbot + Inline Upload]
        Cite[Citation Popover & RAG X-Ray Drawer]
    end

    subgraph Backend["Spring Boot 3.4 RAG Engine (Java 21 · Port 8080)"]
        Ctrl[REST Controllers<br/>/api/documents · /api/chat · /api/health]
        Parse[DocumentParserService<br/>PDFBox · POI · Overlap Chunker]
        Orch[RagOrchestratorService]
        Hybrid[HybridSearchService<br/>Cosine Vector + BM25 + RRF]
        Store[(VectorStore<br/>Embedded Persistent JSON)]
        CohereClient[CohereClientService<br/>Spring RestClient]
    end

    subgraph Cohere["Cohere v2 API Platform"]
        Embed["/v2/embed<br/>embed-v4.0"]
        Rerank["/v2/rerank<br/>rerank-v3.5"]
        Gen["/v2/chat<br/>command-a-03-2025"]
    end

    UI --> Ctrl
    Chat --> Ctrl
    Ctrl --> Orch
    Orch --> Parse
    Orch --> Hybrid
    Orch --> Store
    Orch --> CohereClient
    CohereClient -->|Bearer COHERE_API_KEY| Embed
    CohereClient -->|Bearer COHERE_API_KEY| Rerank
    CohereClient -->|Bearer COHERE_API_KEY| Gen
    Ctrl -->|Answer + Citations + Trace| Cite
```

> For deep-dive sequence diagrams, retrieval formulas, component flows, and scaling trade-offs, read [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md).

---

## Tech Stack

| Layer | Technology | Purpose |
| :--- | :--- | :--- |
| **Backend** | Java 21, Spring Boot 3.4, Maven | REST APIs, orchestration, hybrid search, concurrency |
| **Document Parsing** | Apache PDFBox 3.0, Apache POI 5.3 | Extracts clean text from PDF, DOCX, TXT, MD, CSV |
| **AI & RAG Engine** | Cohere v2 API (`embed-v4.0`, `rerank-v3.5`, `command-a-03-2025`) | Embeddings, cross-encoder reranking, grounded citation chat |
| **Storage** | Thread-safe Embedded Persistent `VectorStore` | Zero-setup local JSON persistence behind a swappable interface |
| **Frontend** | Next.js 15 (App Router), TypeScript, Tailwind CSS, Lucide Icons | Knowledge Vault UI + Floating Glassmorphic RAG Widget |
| **Containerization** | Docker & Docker Compose | One-command local or cloud deployment |

---

## Quick Start (Local Development)

### Prerequisites
* **Java 21** & **Maven 3.9+**
* **Node.js 20+** & **npm**
* A **Cohere API Key** from [dashboard.cohere.com/api-keys](https://dashboard.cohere.com/api-keys)

### 1. Clone & Configure Environment
```bash
git clone https://github.com/PardhuvaSivaSaiGokada/Knowledge-base-RAG.git
cd Knowledge-base-RAG
cp .env.example .env
```
Edit `.env` and set your `COHERE_API_KEY` (never commit `.env`).

### 2. Run Spring Boot Backend
```bash
cd backend
export COHERE_API_KEY="your_cohere_api_key_here"   # PowerShell: $env:COHERE_API_KEY="your_key"
mvn spring-boot:run
```
Verify backend health at `http://localhost:8080/api/health`.

### 3. Run Next.js Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:3000`, upload a PDF/DOCX/MD file (either in the Knowledge Vault or directly inside the bottom-right **Ask CortexRAG** floating chatbot), and start asking questions.

### Alternative: One-Command Docker Compose
```bash
COHERE_API_KEY=your_cohere_api_key_here docker compose up --build
```

---

## Environment Variables

| Variable | Required | Default | Description |
| :--- | :---: | :--- | :--- |
| `COHERE_API_KEY` | **Yes** | — | Cohere API key injected via environment only |
| `COHERE_CHAT_MODEL` | No | `command-a-03-2025` | Cohere v2 chat generation model |
| `COHERE_EMBED_MODEL` | No | `embed-v4.0` | Cohere v2 embedding model |
| `COHERE_RERANK_MODEL` | No | `rerank-v3.5` | Cohere v2 cross-encoder reranker |
| `RAG_CHUNK_SIZE` | No | `900` | Target character size per chunk |
| `RAG_CHUNK_OVERLAP` | No | `180` | Overlap between adjacent chunks |
| `RAG_HYBRID_TOP_K` | No | `15` | Hybrid RRF candidates passed to Rerank |
| `RAG_RERANK_TOP_N` | No | `5` | Top reranked chunks passed to Chat |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:3000` | Comma-separated allowed frontend origins |
| `NEXT_PUBLIC_API_URL` | No | `http://localhost:8080` | Backend base URL used by Next.js |

---

## REST API Reference

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/health` | Returns backend status, Cohere key status, active models, doc/chunk counts |
| `POST` | `/api/documents/upload` | Multipart file upload (`file`) → parses, chunks, embeds, and indexes |
| `GET` | `/api/documents` | Lists all indexed documents with chunk counts and metadata |
| `DELETE` | `/api/documents/{documentId}` | Deletes a document and its vector chunks from the store |
| `POST` | `/api/chat` | Executes Hybrid RAG (`query`, optional `history`, optional `documentIds`) |

**Example `/api/chat` Request:**
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "query": "What is the SLA uptime guarantee in the service agreement?",
    "history": []
  }'
```

---

## Running Backend Tests

```bash
cd backend
mvn test
```

---

## Documentation
* [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md) — Detailed system design, ingestion & query sequence diagrams, RRF/BM25 mechanics, and scalability roadmap.
* [`docs/DEPLOYMENT.md`](./docs/DEPLOYMENT.md) — Production deployment guide for Vercel (frontend) + Render/Cloud Run/Railway (backend).
