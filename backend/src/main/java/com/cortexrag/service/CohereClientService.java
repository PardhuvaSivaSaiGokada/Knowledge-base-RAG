package com.cortexrag.service;

import com.cortexrag.config.CohereProperties;
import com.cortexrag.model.ChatRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Native Cohere v2 API client covering Embed, Rerank, and Grounded Chat with citations.
 * Reads COHERE_API_KEY strictly from environment configuration.
 */
@Service
public class CohereClientService {

    private static final Logger log = LoggerFactory.getLogger(CohereClientService.class);
    private static final int EMBED_BATCH_SIZE = 96;

    private final RestClient restClient;
    private final CohereProperties props;

    public CohereClientService(RestClient cohereRestClient, CohereProperties props) {
        this.restClient = cohereRestClient;
        this.props = props;
    }

    public List<List<Double>> embedTexts(List<String> texts, String inputType) {
        ensureApiKey();
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }

        List<List<Double>> allEmbeddings = new ArrayList<>();
        for (int i = 0; i < texts.size(); i += EMBED_BATCH_SIZE) {
            List<String> batch = texts.subList(i, Math.min(i + EMBED_BATCH_SIZE, texts.size()));
            Map<String, Object> body = Map.of(
                    "model", props.embedModel(),
                    "texts", batch,
                    "input_type", inputType,
                    "embedding_types", List.of("float")
            );

            JsonNode response = restClient.post()
                    .uri("/v2/embed")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || !response.has("embeddings") || !response.get("embeddings").has("float")) {
                throw new IllegalStateException("Unexpected response from Cohere /v2/embed endpoint");
            }

            JsonNode floatVectors = response.get("embeddings").get("float");
            for (JsonNode vecNode : floatVectors) {
                List<Double> vector = new ArrayList<>(vecNode.size());
                for (JsonNode val : vecNode) {
                    vector.add(val.asDouble());
                }
                allEmbeddings.add(vector);
            }
        }
        return allEmbeddings;
    }

    public List<RerankResult> rerank(String query, List<String> documents, int topN) {
        ensureApiKey();
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }

        Map<String, Object> body = Map.of(
                "model", props.rerankModel(),
                "query", query,
                "documents", documents,
                "top_n", Math.min(topN, documents.size())
        );

        JsonNode response = restClient.post()
                .uri("/v2/rerank")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        List<RerankResult> results = new ArrayList<>();
        if (response != null && response.has("results")) {
            for (JsonNode item : response.get("results")) {
                results.add(new RerankResult(
                        item.get("index").asInt(),
                        item.get("relevance_score").asDouble()
                ));
            }
        }
        return results;
    }

    public GroundedChatResult chatWithDocuments(
            String query,
            List<ChatRequest.ChatHistoryMessage> history,
            List<Map<String, Object>> documents
    ) {
        ensureApiKey();

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of(
                "role", "system",
                "content", """
                        You are CortexRAG, a precise enterprise knowledge-base assistant.
                        Answer the user's question using ONLY the provided reference documents.
                        Be concise, structured, and factual. If the documents do not contain enough
                        information to answer, clearly state what is missing rather than guessing.
                        """
        ));

        if (history != null) {
            int start = Math.max(0, history.size() - 6);
            for (int i = start; i < history.size(); i++) {
                ChatRequest.ChatHistoryMessage msg = history.get(i);
                if (msg.role() != null && msg.content() != null && !msg.content().isBlank()) {
                    String role = msg.role().equalsIgnoreCase("assistant") ? "assistant" : "user";
                    messages.add(Map.of("role", role, "content", msg.content()));
                }
            }
        }
        messages.add(Map.of("role", "user", "content", query));

        Map<String, Object> body = new HashMap<>();
        body.put("model", props.chatModel());
        body.put("messages", messages);
        body.put("temperature", 0.2);
        if (documents != null && !documents.isEmpty()) {
            body.put("documents", documents);
        }

        JsonNode response = restClient.post()
                .uri("/v2/chat")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (response == null || !response.has("message")) {
            throw new IllegalStateException("Unexpected response from Cohere /v2/chat endpoint");
        }

        JsonNode messageNode = response.get("message");
        StringBuilder answerBuilder = new StringBuilder();
        if (messageNode.has("content") && messageNode.get("content").isArray()) {
            for (JsonNode block : messageNode.get("content")) {
                if (block.has("text")) {
                    answerBuilder.append(block.get("text").asText());
                }
            }
        }

        List<String> citedDocumentIds = new ArrayList<>();
        if (messageNode.has("citations") && messageNode.get("citations").isArray()) {
            for (JsonNode citation : messageNode.get("citations")) {
                if (citation.has("sources") && citation.get("sources").isArray()) {
                    for (JsonNode source : citation.get("sources")) {
                        if (source.has("id")) {
                            String id = source.get("id").asText();
                            if (!citedDocumentIds.contains(id)) {
                                citedDocumentIds.add(id);
                            }
                        }
                    }
                }
            }
        }

        log.debug("Cohere chat completed with {} cited sources", citedDocumentIds.size());
        return new GroundedChatResult(answerBuilder.toString().trim(), citedDocumentIds);
    }

    private void ensureApiKey() {
        if (!props.isConfigured()) {
            throw new IllegalStateException(
                    "COHERE_API_KEY environment variable is not set. Please configure COHERE_API_KEY and restart.");
        }
    }

    public record RerankResult(int index, double relevanceScore) {}
    public record GroundedChatResult(String answer, List<String> citedDocumentIds) {}
}
