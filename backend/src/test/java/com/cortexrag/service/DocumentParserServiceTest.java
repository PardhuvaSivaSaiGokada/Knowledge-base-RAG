package com.cortexrag.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentParserServiceTest {

    private final DocumentParserService parserService = new DocumentParserService();

    @Test
    void chunkTextSplitsLongDocumentWithOverlap() {
        String paragraph = "Spring Boot simplifies microservice development with auto-configuration and embedded servers. ";
        String text = paragraph.repeat(20);

        List<String> chunks = parserService.chunkText(text, 400, 80);

        assertThat(chunks).hasSizeGreaterThan(3);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(420));
    }

    @Test
    void chunkTextReturnsSingleChunkForShortInput() {
        List<String> chunks = parserService.chunkText("Short knowledge note.", 900, 180);
        assertThat(chunks).containsExactly("Short knowledge note.");
    }

    @Test
    void chunkTextReturnsEmptyForBlankInput() {
        assertThat(parserService.chunkText("   \n\t  ", 900, 180)).isEmpty();
    }
}
