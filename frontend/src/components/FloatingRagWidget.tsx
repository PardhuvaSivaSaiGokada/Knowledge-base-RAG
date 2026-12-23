"use client";

import React, { useEffect, useRef, useState } from "react";
import { ChatMessage, DocumentSummary } from "@/lib/types";
import { sendChatQuery } from "@/lib/api";
import { CitationPopover } from "./CitationPopover";
import { RagTraceDrawer } from "./RagTraceDrawer";
import {
  MessageSquare,
  X,
  Maximize2,
  Minimize2,
  Paperclip,
  Send,
  Sparkles,
  Loader2,
  FileCheck2,
  AlertCircle,
} from "lucide-react";

interface FloatingRagWidgetProps {
  isOpen: boolean;
  setIsOpen: (open: boolean) => void;
  documents: DocumentSummary[];
  selectedDocIds: string[];
  onUploadFile: (file: File) => Promise<DocumentSummary | null>;
  isDark: boolean;
}

export function FloatingRagWidget({
  isOpen,
  setIsOpen,
  documents,
  selectedDocIds,
  onUploadFile,
  isDark,
}: FloatingRagWidgetProps) {
  const [expanded, setExpanded] = useState(false);
  const [input, setInput] = useState("");
  const [sending, setSending] = useState(false);
  const [uploadingInline, setUploadingInline] = useState(false);
  const [dragOver, setDragOver] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      id: "welcome",
      role: "assistant",
      content:
        "Hi! I'm CortexRAG. Upload any PDF, DOCX, TXT, or Markdown file using the paperclip button (or drag & drop it right here), and ask me anything—I'll retrieve, rerank, and cite the exact passages using Cohere.",
      timestamp: new Date().toISOString(),
    },
  ]);

  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inlineFileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, sending, isOpen]);

  const handleInlineUpload = async (file: File) => {
    setUploadingInline(true);
    try {
      const summary = await onUploadFile(file);
      if (summary) {
        setMessages((prev) => [
          ...prev,
          {
            id: `upload-${Date.now()}`,
            role: "assistant",
            content: `Indexed **${summary.fileName}** (${summary.chunkCount} semantic chunks ready). Ask me anything about this document!`,
            timestamp: new Date().toISOString(),
          },
        ]);
      }
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: `err-${Date.now()}`,
          role: "assistant",
          content:
            err instanceof Error
              ? `Upload failed: ${err.message}`
              : "Upload failed.",
          timestamp: new Date().toISOString(),
          isError: true,
        },
      ]);
    } finally {
      setUploadingInline(false);
    }
  };

  const handleSend = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const trimmed = input.trim();
    if (!trimmed || sending) return;

    const userMsg: ChatMessage = {
      id: `user-${Date.now()}`,
      role: "user",
      content: trimmed,
      timestamp: new Date().toISOString(),
    };

    setMessages((prev) => [...prev, userMsg]);
    setInput("");
    setSending(true);

    try {
      const historyPayload = messages
        .filter((m) => m.id !== "welcome" && !m.isError)
        .slice(-6)
        .map((m) => ({ role: m.role, content: m.content }));

      const res = await sendChatQuery(trimmed, historyPayload, selectedDocIds);
      setMessages((prev) => [
        ...prev,
        {
          id: `assistant-${Date.now()}`,
          role: "assistant",
          content: res.answer,
          citations: res.citations,
          trace: res.trace,
          timestamp: new Date().toISOString(),
        },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: `err-${Date.now()}`,
          role: "assistant",
          content:
            err instanceof Error
              ? err.message
              : "Could not reach the CortexRAG backend.",
          timestamp: new Date().toISOString(),
          isError: true,
        },
      ]);
    } finally {
      setSending(false);
    }
  };

  return (
    <>
      {/* Floating Launcher Button */}
      {!isOpen && (
        <button
          type="button"
          onClick={() => setIsOpen(true)}
          aria-label="Open CortexRAG Chatbot"
          className="fixed bottom-6 right-6 z-50 group flex items-center gap-3 rounded-full bg-gradient-to-tr from-blue-600 via-blue-500 to-cyan-400 px-5 py-3.5 text-white shadow-sapphire hover:scale-105 active:scale-95 transition-all"
        >
          <div className="relative">
            <MessageSquare className="h-5 w-5" />
            <span className="absolute -top-1 -right-1 flex h-2.5 w-2.5">
              <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-cyan-200 opacity-75" />
              <span className="relative inline-flex rounded-full h-2.5 w-2.5 bg-white" />
            </span>
          </div>
          <span className="text-sm font-semibold tracking-tight">
            Ask CortexRAG
          </span>
          {documents.length > 0 && (
            <span className="rounded-full bg-white/20 px-2 py-0.5 text-xs font-semibold">
              {documents.length}
            </span>
          )}
        </button>
      )}

      {/* Expandable Glassmorphic Chat Panel */}
      {isOpen && (
        <div
          onDragOver={(e) => {
            e.preventDefault();
            setDragOver(true);
          }}
          onDragLeave={() => setDragOver(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragOver(false);
            const file = e.dataTransfer.files?.[0];
            if (file) handleInlineUpload(file);
          }}
          className={`fixed z-50 flex flex-col overflow-hidden animate-fade-up transition-all duration-300 ${
            expanded
              ? "inset-4 md:inset-8 rounded-3xl"
              : "bottom-6 right-6 w-[calc(100vw-2rem)] sm:w-[440px] h-[640px] max-h-[85vh] rounded-3xl"
          } ${
            isDark
              ? "glass-panel-dark shadow-glass text-slate-100"
              : "glass-panel-light shadow-glass-light text-slate-900"
          }`}
        >
          {/* Drag Overlay */}
          {dragOver && (
            <div className="absolute inset-0 z-30 flex flex-col items-center justify-center bg-blue-600/25 backdrop-blur-md border-2 border-dashed border-blue-400 rounded-3xl">
              <Paperclip className="h-10 w-10 text-blue-300 mb-2" />
              <p className="text-sm font-semibold text-white">
                Drop file to index into CortexRAG
              </p>
            </div>
          )}

          {/* Header */}
          <div
            className={`flex items-center justify-between px-5 py-4 border-b ${
              isDark
                ? "border-slate-700/50 bg-slate-900/40"
                : "border-slate-200/80 bg-white/60"
            }`}
          >
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-2xl bg-gradient-to-tr from-blue-600 to-cyan-400 text-white shadow-sm">
                <Sparkles className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold leading-tight">
                  CortexRAG Assistant
                </h3>
                <p
                  className={`text-[11px] flex items-center gap-1.5 ${
                    isDark ? "text-slate-400" : "text-slate-500"
                  }`}
                >
                  <FileCheck2 className="h-3 w-3 text-emerald-400" />
                  {selectedDocIds.length > 0
                    ? `Searching ${selectedDocIds.length} selected file(s)`
                    : `${documents.length} document${
                        documents.length === 1 ? "" : "s"
                      } in knowledge base`}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={() => setExpanded((v) => !v)}
                className={`rounded-xl p-2 transition-colors ${
                  isDark ? "hover:bg-white/10" : "hover:bg-slate-200/70"
                }`}
                title={expanded ? "Restore size" : "Expand fullscreen"}
              >
                {expanded ? (
                  <Minimize2 className="h-4 w-4" />
                ) : (
                  <Maximize2 className="h-4 w-4" />
                )}
              </button>
              <button
                type="button"
                onClick={() => setIsOpen(false)}
                className={`rounded-xl p-2 transition-colors ${
                  isDark ? "hover:bg-white/10" : "hover:bg-slate-200/70"
                }`}
                title="Close chat"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Messages */}
          <div className="flex-1 overflow-y-auto px-4 py-4 space-y-4">
            {messages.map((msg) => {
              const isUser = msg.role === "user";
              return (
                <div
                  key={msg.id}
                  className={`flex flex-col ${
                    isUser ? "items-end" : "items-start"
                  }`}
                >
                  <div
                    className={`max-w-[88%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                      isUser
                        ? "bg-gradient-to-tr from-blue-600 to-blue-500 text-white rounded-br-md shadow-sm"
                        : msg.isError
                        ? "bg-rose-500/15 border border-rose-500/30 text-rose-300 rounded-bl-md"
                        : isDark
                        ? "bg-slate-800/80 border border-slate-700/60 text-slate-100 rounded-bl-md"
                        : "bg-white/90 border border-slate-200 text-slate-800 rounded-bl-md shadow-sm"
                    }`}
                  >
                    {msg.isError && (
                      <div className="flex items-center gap-1.5 font-semibold mb-1 text-xs">
                        <AlertCircle className="h-3.5 w-3.5" />
                        Error
                      </div>
                    )}
                    <div className="whitespace-pre-wrap">{msg.content}</div>
                  </div>

                  {!isUser && msg.citations && msg.citations.length > 0 && (
                    <div className="max-w-[92%]">
                      <CitationPopover
                        citations={msg.citations}
                        isDark={isDark}
                      />
                    </div>
                  )}

                  {!isUser && msg.trace && (
                    <div className="max-w-[92%]">
                      <RagTraceDrawer trace={msg.trace} isDark={isDark} />
                    </div>
                  )}
                </div>
              );
            })}

            {(sending || uploadingInline) && (
              <div className="flex items-center gap-2 text-xs text-blue-400 px-1">
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                <span>
                  {uploadingInline
                    ? "Parsing, chunking & embedding document via Cohere..."
                    : "Running Hybrid Search → Cohere Rerank → Grounded Chat..."}
                </span>
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>

          {/* Input Bar */}
          <form
            onSubmit={handleSend}
            className={`p-3 border-t ${
              isDark
                ? "border-slate-700/50 bg-slate-900/50"
                : "border-slate-200/80 bg-white/70"
            }`}
          >
            <div
              className={`flex items-center gap-2 rounded-2xl px-2.5 py-2 border transition-colors ${
                isDark
                  ? "bg-slate-950/70 border-slate-700/70 focus-within:border-blue-500"
                  : "bg-white border-slate-300 focus-within:border-blue-500"
              }`}
            >
              <button
                type="button"
                disabled={uploadingInline}
                onClick={() => inlineFileInputRef.current?.click()}
                className={`rounded-xl p-2 transition-colors ${
                  isDark
                    ? "text-slate-400 hover:text-blue-400 hover:bg-white/5"
                    : "text-slate-500 hover:text-blue-600 hover:bg-slate-100"
                }`}
                title="Upload document (PDF, DOCX, TXT, MD, CSV)"
              >
                {uploadingInline ? (
                  <Loader2 className="h-4 w-4 animate-spin text-blue-500" />
                ) : (
                  <Paperclip className="h-4 w-4" />
                )}
              </button>
              <input
                ref={inlineFileInputRef}
                type="file"
                accept=".pdf,.docx,.txt,.md,.csv,.json"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) handleInlineUpload(file);
                  e.target.value = "";
                }}
              />

              <input
                type="text"
                value={input}
                onChange={(e) => setInput(e.target.value)}
                placeholder="Ask a question about your uploaded files..."
                className="flex-1 bg-transparent text-sm outline-none placeholder:opacity-50"
              />

              <button
                type="submit"
                disabled={!input.trim() || sending}
                className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-600 hover:bg-blue-500 disabled:opacity-40 text-white transition-all"
                title="Send message"
              >
                <Send className="h-4 w-4" />
              </button>
            </div>
          </form>
        </div>
      )}
    </>
  );
}
