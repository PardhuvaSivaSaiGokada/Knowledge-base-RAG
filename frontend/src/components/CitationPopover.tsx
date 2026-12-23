"use client";

import React, { useState } from "react";
import { Citation } from "@/lib/types";
import { FileText, ChevronDown, ChevronUp, Sparkles } from "lucide-react";

interface CitationPopoverProps {
  citations: Citation[];
  isDark: boolean;
}

export function CitationPopover({ citations, isDark }: CitationPopoverProps) {
  const [activeId, setActiveId] = useState<string | null>(null);

  if (!citations || citations.length === 0) return null;

  const activeCitation = citations.find((c) => c.chunkId === activeId) || null;

  return (
    <div className="mt-2.5 space-y-2">
      <div className="flex flex-wrap gap-1.5">
        {citations.map((c, idx) => {
          const isSelected = activeId === c.chunkId;
          const pct = Math.round(c.rerankScore * 100);
          return (
            <button
              key={c.chunkId}
              type="button"
              onClick={() => setActiveId(isSelected ? null : c.chunkId)}
              className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[11px] font-medium transition-all ${
                isSelected
                  ? "bg-blue-500 text-white shadow-sm"
                  : isDark
                  ? "bg-blue-500/15 text-blue-200 hover:bg-blue-500/25 border border-blue-400/25"
                  : "bg-blue-50 text-blue-700 hover:bg-blue-100 border border-blue-200"
              }`}
              title={`Click to inspect source chunk #${c.chunkIndex} from ${c.fileName}`}
            >
              <span className="font-semibold">[{idx + 1}]</span>
              <FileText className="h-3 w-3 shrink-0" />
              <span className="max-w-[130px] truncate">{c.fileName}</span>
              <span className="opacity-75">· {pct}%</span>
              {isSelected ? (
                <ChevronUp className="h-3 w-3" />
              ) : (
                <ChevronDown className="h-3 w-3" />
              )}
            </button>
          );
        })}
      </div>

      {activeCitation && (
        <div
          className={`animate-fade-up rounded-xl p-3 text-xs leading-relaxed border ${
            isDark
              ? "bg-slate-900/90 border-blue-400/25 text-slate-200"
              : "bg-white/95 border-blue-200 text-slate-700 shadow-sm"
          }`}
        >
          <div className="mb-1.5 flex items-center justify-between gap-2">
            <span className="font-semibold text-blue-400 flex items-center gap-1.5 truncate">
              <Sparkles className="h-3.5 w-3.5 shrink-0" />
              {activeCitation.fileName} — Chunk #{activeCitation.chunkIndex}
            </span>
            <span
              className={`shrink-0 rounded-md px-1.5 py-0.5 text-[10px] font-semibold ${
                isDark
                  ? "bg-emerald-500/15 text-emerald-300"
                  : "bg-emerald-50 text-emerald-700"
              }`}
            >
              Rerank {(activeCitation.rerankScore * 100).toFixed(1)}%
            </span>
          </div>
          <p className="whitespace-pre-wrap opacity-90 max-h-40 overflow-y-auto pr-1">
            {activeCitation.snippet}
          </p>
        </div>
      )}
    </div>
  );
}
