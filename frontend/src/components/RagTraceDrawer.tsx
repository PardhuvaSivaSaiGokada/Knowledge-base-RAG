"use client";

import React, { useState } from "react";
import { RetrievalTrace } from "@/lib/types";
import { Activity, ChevronDown, ChevronUp, Cpu, Clock } from "lucide-react";

interface RagTraceDrawerProps {
  trace?: RetrievalTrace;
  isDark: boolean;
}

export function RagTraceDrawer({ trace, isDark }: RagTraceDrawerProps) {
  const [open, setOpen] = useState(false);

  if (!trace || trace.totalChunksScanned === 0) return null;

  return (
    <div className="mt-2">
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        className={`inline-flex items-center gap-1.5 text-[11px] font-medium transition-colors ${
          isDark
            ? "text-slate-400 hover:text-blue-300"
            : "text-slate-500 hover:text-blue-600"
        }`}
      >
        <Activity className="h-3 w-3" />
        <span>
          RAG X-Ray · {trace.rerankedCount}/{trace.totalChunksScanned} chunks ·{" "}
          {trace.totalLatencyMs}ms
        </span>
        {open ? (
          <ChevronUp className="h-3 w-3" />
        ) : (
          <ChevronDown className="h-3 w-3" />
        )}
      </button>

      {open && (
        <div
          className={`mt-2 animate-fade-up rounded-xl p-3 text-[11px] border space-y-2 ${
            isDark
              ? "bg-slate-950/75 border-slate-700/60 text-slate-300"
              : "bg-slate-50/90 border-slate-200 text-slate-700"
          }`}
        >
          <div className="grid grid-cols-3 gap-2">
            <div
              className={`rounded-lg p-2 ${
                isDark ? "bg-slate-900/90" : "bg-white border border-slate-200/70"
              }`}
            >
              <div className="text-[10px] uppercase tracking-wider opacity-60">
                Hybrid RRF
              </div>
              <div className="mt-0.5 font-semibold text-blue-400">
                {trace.vectorMatches} vec + {trace.bm25Matches} BM25
              </div>
            </div>
            <div
              className={`rounded-lg p-2 ${
                isDark ? "bg-slate-900/90" : "bg-white border border-slate-200/70"
              }`}
            >
              <div className="text-[10px] uppercase tracking-wider opacity-60">
                Reranked Top
              </div>
              <div className="mt-0.5 font-semibold text-emerald-400">
                {trace.rerankedCount} of {trace.hybridFusedCount}
              </div>
            </div>
            <div
              className={`rounded-lg p-2 ${
                isDark ? "bg-slate-900/90" : "bg-white border border-slate-200/70"
              }`}
            >
              <div className="text-[10px] uppercase tracking-wider opacity-60">
                Total Latency
              </div>
              <div className="mt-0.5 font-semibold flex items-center gap-1">
                <Clock className="h-3 w-3 text-amber-400" />
                {trace.totalLatencyMs}ms
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-slate-700/30 text-[10px] opacity-80">
            <span className="flex items-center gap-1">
              <Cpu className="h-3 w-3 text-blue-400" />
              Embed: {trace.embedModel} ({trace.embedLatencyMs}ms) · Rerank:{" "}
              {trace.rerankModel} ({trace.rerankLatencyMs}ms) · Chat:{" "}
              {trace.chatModel} ({trace.chatLatencyMs}ms)
            </span>
          </div>
        </div>
      )}
    </div>
  );
}
