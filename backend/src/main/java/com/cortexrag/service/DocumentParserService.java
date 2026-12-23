package com.cortexrag.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Extracts text from PDF, DOCX, TXT, MD, and CSV uploads and splits text into
 * sentence-aware overlapping chunks for optimal semantic + keyword retrieval.
 */
@Service
public class DocumentParserService {

    public String extractText(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() != null
                ? file.getOriginalFilename().toLowerCase(Locale.ROOT)
                : "";

        if (filename.endsWith(".pdf")) {
            return extractPdf(file.getBytes());
        } else if (filename.endsWith(".docx")) {
            try (InputStream is = file.getInputStream()) {
                return extractDocx(is);
            }
        } else if (filename.endsWith(".txt") || filename.endsWith(".md") || filename.endsWith(".csv") || filename.endsWith(".json")) {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } else {
            throw new IllegalArgumentException(
                    "Unsupported file format. Supported formats: .pdf, .docx, .txt, .md, .csv, .json");
        }
    }

    private String extractPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    private String extractDocx(InputStream is) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }

    /**
     * Splits raw text into overlapping chunks while respecting paragraph and sentence boundaries.
     */
    public List<String> chunkText(String rawText, int chunkSize, int chunkOverlap) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        String normalized = rawText
                .replace("\r\n", "\n")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();

        if (normalized.length() <= chunkSize) {
            return List.of(normalized);
        }

        List<String> chunks = new ArrayList<>();
        int start = 0;
        int len = normalized.length();
        int safeOverlap = Math.min(chunkOverlap, Math.max(0, chunkSize / 3));

        while (start < len) {
            int end = Math.min(start + chunkSize, len);
            if (end < len) {
                int splitPoint = findNaturalBoundary(normalized, start, end);
                if (splitPoint > start + (chunkSize / 2)) {
                    end = splitPoint;
                }
            }

            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }

            if (end >= len) {
                break;
            }
            start = Math.max(start + 1, end - safeOverlap);
        }

        return chunks;
    }

    private int findNaturalBoundary(String text, int start, int end) {
        int paragraphBreak = text.lastIndexOf("\n\n", end);
        if (paragraphBreak > start) {
            return paragraphBreak + 2;
        }
        int sentenceBreak = Math.max(
                text.lastIndexOf(". ", end),
                Math.max(text.lastIndexOf("? ", end), text.lastIndexOf("! ", end))
        );
        if (sentenceBreak > start) {
            return sentenceBreak + 2;
        }
        int spaceBreak = text.lastIndexOf(' ', end);
        return spaceBreak > start ? spaceBreak : end;
    }
}
