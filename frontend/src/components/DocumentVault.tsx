"use client";

import React, { useRef, useState } from "react";
import { DocumentSummary } from "@/lib/types";
import {
  UploadCloud,
  FileText,
  Trash2,
  CheckCircle2,
  Loader2,
  Database,
  Filter,
} from "lucide-react";

interface DocumentVaultProps {
  documents: DocumentSummary[];
  selectedDocIds: string[];
  onToggleSelect: (docId: string) => void;
  onUpload: (file: File) => Promise<void>;
  onDelete: (docId: string) => Promise<void>;
  uploading: boolean;
  isDark: boolean;
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function DocumentVault({
  documents,
  selectedDocIds,
  onToggleSelect,
  onUpload,
  onDelete,
  uploading,
  isDark,
}: DocumentVaultProps) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [dragActive, setDragActive] = useState(false);

  const handleFiles = async (files: FileList | null) => {
    if (!files || files.length === 0) return;
    for (const file of Array.from(files)) {
      await onUpload(file);
    }
  };

  return (
    <section
      className={`rounded-3xl p-6 transition-all ${
        isDark
          ? "glass-panel-dark shadow-glass"
          : "glass-panel-light shadow-glass-light"
      }`}
    >
      <div className="flex flex-wrap items-center justify-between gap-4 mb-5">
        <div>
          <div className="flex items-center gap-2">
            <Database className="h-5 w-5 text-blue-500" />
            <h2 className="text-lg font-semibold tracking-tight">
              Knowledge Vault
            </h2>
          </div>
          <p
            className={`text-sm mt-0.5 ${
              isDark ? "text-slate-400" : "text-slate-600"
            }`}
          >
            Upload PDF, DOCX, TXT, MD, or CSV files. Click a file card to scope
            retrieval, or leave all unselected to search everything.
          </p>
        </div>

        <div className="flex items-center gap-2">
          {selectedDocIds.length > 0 && (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-blue-500/15 border border-blue-400/30 px-3 py-1 text-xs font-medium text-blue-400">
              <Filter className="h-3.5 w-3.5" />
              Scoped to {selectedDocIds.length} doc
              {selectedDocIds.length > 1 ? "s" : ""}
            </span>
          )}
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            disabled={uploading}
            className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-500 disabled:opacity-60 px-4 py-2 text-sm font-medium text-white shadow-sapphire transition-all"
          >
            {uploading ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <UploadCloud className="h-4 w-4" />
            )}
            {uploading ? "Indexing..." : "Upload Files"}
          </button>
          <input
            ref={fileInputRef}
            type="file"
            multiple
            accept=".pdf,.docx,.txt,.md,.csv,.json"
            className="hidden"
            onChange={(e) => {
              handleFiles(e.target.files);
              e.target.value = "";
            }}
          />
        </div>
      </div>

      {/* Drag and drop zone */}
      <div
        onDragOver={(e) => {
          e.preventDefault();
          setDragActive(true);
        }}
        onDragLeave={() => setDragActive(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragActive(false);
          handleFiles(e.dataTransfer.files);
        }}
        onClick={() => fileInputRef.current?.click()}
        className={`cursor-pointer rounded-2xl border-2 border-dashed p-6 text-center transition-all mb-6 ${
          dragActive
            ? "border-blue-500 bg-blue-500/10"
            : isDark
            ? "border-slate-700/80 hover:border-blue-500/60 bg-slate-900/40"
            : "border-slate-300 hover:border-blue-400 bg-white/50"
        }`}
      >
        <UploadCloud className="mx-auto h-8 w-8 text-blue-500 mb-2" />
        <p className="text-sm font-medium">
          Drop documents here or click to browse
        </p>
        <p
          className={`text-xs mt-1 ${
            isDark ? "text-slate-400" : "text-slate-500"
          }`}
        >
          Automatically parsed, chunked with overlap, and embedded via Cohere{" "}
          <code className="font-mono text-blue-400">embed-v4.0</code>
        </p>
      </div>

      {/* Document Grid */}
      {documents.length === 0 ? (
        <div
          className={`rounded-2xl p-8 text-center text-sm ${
            isDark
              ? "bg-slate-900/40 text-slate-400"
              : "bg-slate-100/80 text-slate-500"
          }`}
        >
          No documents indexed yet. Upload a file here or directly inside the
          bottom-right CortexRAG chatbot.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3.5">
          {documents.map((doc) => {
            const isSelected = selectedDocIds.includes(doc.documentId);
            return (
              <div
                key={doc.documentId}
                onClick={() => onToggleSelect(doc.documentId)}
                className={`group cursor-pointer rounded-2xl p-4 border transition-all ${
                  isSelected
                    ? "border-blue-500 bg-blue-500/15"
                    : isDark
                    ? "border-slate-800 bg-slate-900/60 hover:border-slate-600"
                    : "border-slate-200 bg-white/80 hover:border-blue-300"
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <div
                      className={`rounded-xl p-2 ${
                        isSelected
                          ? "bg-blue-500 text-white"
                          : isDark
                          ? "bg-blue-500/15 text-blue-400"
                          : "bg-blue-50 text-blue-600"
                      }`}
                    >
                      <FileText className="h-4 w-4" />
                    </div>
                    <div className="min-w-0">
                      <p className="text-sm font-medium truncate">
                        {doc.fileName}
                      </p>
                      <p
                        className={`text-xs ${
                          isDark ? "text-slate-400" : "text-slate-500"
                        }`}
                      >
                        {doc.fileType} · {formatBytes(doc.fileSizeBytes)} ·{" "}
                        {doc.chunkCount} chunks
                      </p>
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onDelete(doc.documentId);
                    }}
                    className={`rounded-lg p-1.5 opacity-60 hover:opacity-100 transition-all ${
                      isDark
                        ? "hover:bg-rose-500/20 hover:text-rose-400"
                        : "hover:bg-rose-50 hover:text-rose-600"
                    }`}
                    title="Remove from Knowledge Vault"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                <div className="mt-3 flex items-center justify-between text-[11px]">
                  <span className="inline-flex items-center gap-1 text-emerald-400 font-medium">
                    <CheckCircle2 className="h-3.5 w-3.5" />
                    Indexed
                  </span>
                  <span className="opacity-60">
                    {new Date(doc.indexedAt).toLocaleTimeString([], {
                      hour: "2-digit",
                      minute: "2-digit",
                    })}
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}
