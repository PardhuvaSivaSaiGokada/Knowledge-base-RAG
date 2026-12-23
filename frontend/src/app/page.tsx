"use client";

import React, { useCallback, useEffect, useState } from "react";
import { DocumentSummary, HealthStatus } from "@/lib/types";
import {
  deleteDocument,
  fetchHealth,
  listDocuments,
  uploadDocument,
} from "@/lib/api";
import { DocumentVault } from "@/components/DocumentVault";
import { FloatingRagWidget } from "@/components/FloatingRagWidget";
import {
  Sparkles,
  Sun,
  Moon,
  Layers,
  ShieldCheck,
  Search,
  MessageSquare,
  AlertTriangle,
} from "lucide-react";

export default function HomePage() {
  const [isDark, setIsDark] = useState(true);
  const [chatOpen, setChatOpen] = useState(false);
  const [documents, setDocuments] = useState<DocumentSummary[]>([]);
  const [selectedDocIds, setSelectedDocIds] = useState<string[]>([]);
  const [health, setHealth] = useState<HealthStatus | null>(null);
  const [uploading, setUploading] = useState(false);
  const [bannerError, setBannerError] = useState<string | null>(null);

  const refreshData = useCallback(async () => {
    try {
      const [docs, healthData] = await Promise.all([
        listDocuments(),
        fetchHealth(),
      ]);
      setDocuments(docs);
      setHealth(healthData);
      setBannerError(null);
    } catch {
      setBannerError(
        "Unable to connect to Spring Boot backend at http://localhost:8080. Start the backend server with COHERE_API_KEY configured."
      );
    }
  }, []);

  useEffect(() => {
    refreshData();
  }, [refreshData]);

  const toggleTheme = () => {
    setIsDark((prev) => {
      const next = !prev;
      document.documentElement.classList.toggle("dark", next);
      return next;
    });
  };

  const handleUpload = async (file: File): Promise<DocumentSummary | null> => {
    setUploading(true);
    setBannerError(null);
    try {
      const summary = await uploadDocument(file);
      await refreshData();
      return summary;
    } catch (err) {
      const msg =
        err instanceof Error ? err.message : "Failed to upload document.";
      setBannerError(msg);
      throw err;
    } finally {
      setUploading(false);
    }
  };

  const handleDelete = async (docId: string) => {
    try {
      await deleteDocument(docId);
      setSelectedDocIds((prev) => prev.filter((id) => id !== docId));
      await refreshData();
    } catch (err) {
      setBannerError(
        err instanceof Error ? err.message : "Failed to delete document."
      );
    }
  };

  const handleToggleSelect = (docId: string) => {
    setSelectedDocIds((prev) =>
      prev.includes(docId)
        ? prev.filter((id) => id !== docId)
        : [...prev, docId]
    );
  };

  return (
    <div
      className={`min-h-screen relative overflow-x-hidden transition-colors duration-300 ${
        isDark
          ? "bg-slate-950 text-slate-100"
          : "bg-slate-100 text-slate-900"
      }`}
    >
      {/* Ambient Glassmorphic Gradients */}
      <div className="pointer-events-none fixed inset-0 overflow-hidden">
        <div className="absolute -top-40 -left-24 h-96 w-96 rounded-full bg-blue-600/20 blur-3xl" />
        <div className="absolute top-1/3 -right-24 h-96 w-96 rounded-full bg-cyan-500/15 blur-3xl" />
      </div>

      {/* Top Navigation */}
      <header className="relative z-10 max-w-6xl mx-auto px-6 py-5 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-tr from-blue-600 to-cyan-400 text-white shadow-sapphire">
            <Sparkles className="h-5 w-5" />
          </div>
          <div>
            <span className="text-lg font-bold tracking-tight">CortexRAG</span>
            <span className="ml-2 rounded-full bg-blue-500/15 border border-blue-400/30 px-2.5 py-0.5 text-[11px] font-semibold text-blue-400">
              Cohere v2 + Spring Boot
            </span>
          </div>
        </div>

        <div className="flex items-center gap-3">
          {health && (
            <div
              className={`hidden sm:flex items-center gap-2 rounded-full px-3.5 py-1.5 text-xs font-medium border ${
                health.cohereConfigured
                  ? isDark
                    ? "bg-emerald-500/10 border-emerald-500/30 text-emerald-300"
                    : "bg-emerald-50 border-emerald-200 text-emerald-700"
                  : "bg-amber-500/15 border-amber-500/30 text-amber-300"
              }`}
            >
              <span
                className={`h-2 w-2 rounded-full ${
                  health.cohereConfigured ? "bg-emerald-400" : "bg-amber-400"
                }`}
              />
              {health.cohereConfigured
                ? `Cohere Ready · ${health.chunkCount} chunks`
                : "COHERE_API_KEY not set"}
            </div>
          )}

          <button
            type="button"
            onClick={toggleTheme}
            className={`rounded-xl p-2.5 border transition-colors ${
              isDark
                ? "border-slate-800 bg-slate-900/70 hover:bg-slate-800 text-slate-200"
                : "border-slate-200 bg-white hover:bg-slate-50 text-slate-700"
            }`}
            title="Toggle Light / Dark Theme"
          >
            {isDark ? (
              <Sun className="h-4 w-4" />
            ) : (
              <Moon className="h-4 w-4" />
            )}
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="relative z-10 max-w-6xl mx-auto px-6 pb-28 space-y-8">
        {bannerError && (
          <div className="flex items-center gap-3 rounded-2xl bg-amber-500/15 border border-amber-500/30 px-4 py-3 text-sm text-amber-300">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>{bannerError}</span>
          </div>
        )}

        {/* Hero Section */}
        <section className="pt-4 grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
          <div className="lg:col-span-7 space-y-4">
            <h1 className="text-3xl sm:text-4xl font-bold tracking-tight leading-tight">
              Hybrid Knowledge-Base Search with{" "}
              <span className="bg-gradient-to-r from-blue-400 to-cyan-300 bg-clip-text text-transparent">
                Verified Citations
              </span>
            </h1>
            <p
              className={`text-base leading-relaxed max-w-2xl ${
                isDark ? "text-slate-400" : "text-slate-600"
              }`}
            >
              Upload enterprise documents and query them through a floating
              glassmorphic AI assistant powered by Cohere{" "}
              <code className="font-mono text-blue-400">embed-v4.0</code>,{" "}
              Hybrid Vector + BM25 RRF retrieval,{" "}
              <code className="font-mono text-blue-400">rerank-v3.5</code>, and{" "}
              <code className="font-mono text-blue-400">command-a</code>.
            </p>
            <div className="pt-2 flex flex-wrap gap-3">
              <button
                type="button"
                onClick={() => setChatOpen(true)}
                className="inline-flex items-center gap-2 rounded-2xl bg-gradient-to-tr from-blue-600 to-cyan-500 px-5 py-3 text-sm font-semibold text-white shadow-sapphire hover:opacity-95 transition-all"
              >
                <MessageSquare className="h-4 w-4" />
                Open Floating Chatbot
              </button>
            </div>
          </div>

          {/* Pipeline Highlights */}
          <div className="lg:col-span-5 grid grid-cols-1 sm:grid-cols-3 lg:grid-cols-1 gap-3">
            {[
              {
                icon: Layers,
                title: "Hybrid Vector + BM25",
                desc: "Reciprocal Rank Fusion catches both semantics and exact error codes.",
              },
              {
                icon: Search,
                title: "Cohere Rerank Precision",
                desc: "Cross-encoder scoring filters noisy chunks before generation.",
              },
              {
                icon: ShieldCheck,
                title: "Grounded Citations & X-Ray",
                desc: "Inspect exact source passages, scores, and pipeline latency.",
              },
            ].map((card) => (
              <div
                key={card.title}
                className={`rounded-2xl p-4 flex items-start gap-3 ${
                  isDark
                    ? "glass-panel-dark"
                    : "glass-panel-light shadow-sm"
                }`}
              >
                <div className="rounded-xl bg-blue-500/15 p-2 text-blue-400 shrink-0">
                  <card.icon className="h-4 w-4" />
                </div>
                <div>
                  <h3 className="text-sm font-semibold">{card.title}</h3>
                  <p
                    className={`text-xs mt-0.5 ${
                      isDark ? "text-slate-400" : "text-slate-600"
                    }`}
                  >
                    {card.desc}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* Document Vault */}
        <DocumentVault
          documents={documents}
          selectedDocIds={selectedDocIds}
          onToggleSelect={handleToggleSelect}
          onUpload={async (file) => {
            await handleUpload(file);
          }}
          onDelete={handleDelete}
          uploading={uploading}
          isDark={isDark}
        />
      </main>

      {/* Floating Glassmorphic RAG Chatbot */}
      <FloatingRagWidget
        isOpen={chatOpen}
        setIsOpen={setChatOpen}
        documents={documents}
        selectedDocIds={selectedDocIds}
        onUploadFile={handleUpload}
        isDark={isDark}
      />
    </div>
  );
}
