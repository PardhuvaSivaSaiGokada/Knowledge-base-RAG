export interface DocumentSummary {
  documentId: string;
  fileName: string;
  fileType: string;
  fileSizeBytes: number;
  chunkCount: number;
  indexedAt: string;
}

export interface Citation {
  chunkId: string;
  documentId: string;
  fileName: string;
  chunkIndex: number;
  snippet: string;
  rerankScore: number;
}

export interface RetrievalTrace {
  totalChunksScanned: number;
  vectorMatches: number;
  bm25Matches: number;
  hybridFusedCount: number;
  rerankedCount: number;
  embedLatencyMs: number;
  rerankLatencyMs: number;
  chatLatencyMs: number;
  totalLatencyMs: number;
  embedModel: string;
  rerankModel: string;
  chatModel: string;
}

export interface ChatResponse {
  answer: string;
  citations: Citation[];
  trace: RetrievalTrace;
}

export interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  citations?: Citation[];
  trace?: RetrievalTrace;
  timestamp: string;
  isError?: boolean;
}

export interface HealthStatus {
  status: string;
  cohereConfigured: boolean;
  models: {
    chat: string;
    embed: string;
    rerank: string;
  };
  documentCount: number;
  chunkCount: number;
}
