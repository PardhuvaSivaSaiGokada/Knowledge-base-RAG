import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "CortexRAG — Hybrid Knowledge-Base AI Search",
  description:
    "Enterprise Knowledge-Base RAG powered by Cohere v2 (Embed, Rerank, Command A) and Spring Boot 3.",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="en" className="dark">
      <body className="min-h-screen font-sans bg-slate-950 text-slate-100">
        {children}
      </body>
    </html>
  );
}
