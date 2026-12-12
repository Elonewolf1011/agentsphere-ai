package com.agentsphere.ai.llm;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class OllamaChatService {

    private static final Logger log =
            LoggerFactory.getLogger(OllamaChatService.class);

    private final RestClient ollamaRestClient;
    private final String chatModel;
    private final ObjectMapper objectMapper;

    public OllamaChatService(

            @Qualifier("ollamaRestClient")
            RestClient ollamaRestClient,

            @Value("${ollama.chat-model:llama3.2:3b}")
            String chatModel,

            ObjectMapper objectMapper) {

        this.ollamaRestClient = ollamaRestClient;
        this.chatModel = chatModel;
        this.objectMapper = objectMapper;
    }

    public String generateResponse(String prompt) {

        return generate(
                prompt,
                null,
                null,
                0.3,
                200
        );
    }

    // Used by the existing relevance reranking service.
    public String generateJsonResponse(
            String systemPrompt,
            String prompt) {

        validateSystemPrompt(systemPrompt);

        return generate(
                prompt,
                systemPrompt,
                "json",
                0.0,
                150
        );
    }

    // Generate and validate a structured business comment.
    public String generateComment(
            String systemPrompt,
            String prompt) {

        validateSystemPrompt(systemPrompt);

        String response = generate(
                prompt,
                systemPrompt,
                "json",
                0.2,
                250
        );

        JsonNode root;

        try {

            root = objectMapper.readTree(response);

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Ollama returned invalid comment JSON",
                    exception);
        }

        if (root == null
                || !root.isObject()
                || root.size() != 1
                || !root.has("comment")
                || !root.get("comment").isTextual()) {

            throw new IllegalStateException(
                    "Ollama returned an invalid comment structure");
        }

        return root.get("comment").asText().trim();
    }

    private void validateSystemPrompt(String systemPrompt) {

        if (systemPrompt == null || systemPrompt.isBlank()) {

            throw new IllegalArgumentException(
                    "System prompt cannot be empty");
        }
    }

    private String generate(
            String prompt,
            String systemPrompt,
            String format,
            double temperature,
            int maxTokens) {

        if (prompt == null || prompt.isBlank()) {

            throw new IllegalArgumentException(
                    "LLM prompt cannot be empty");
        }

        log.info(
                "Generating AI response using model: {}",
                chatModel);

        long startTime = System.currentTimeMillis();

        GenerateRequest request = new GenerateRequest(
                chatModel,
                prompt,
                systemPrompt,
                format,
                false,
                Map.of(
                        "temperature", temperature,
                        "num_predict", maxTokens
                )
        );

        GenerateResponse response = ollamaRestClient
                .post()
                .uri("/api/generate")
                .body(request)
                .retrieve()
                .body(GenerateResponse.class);

        if (response == null
                || response.response() == null
                || response.response().isBlank()
                || !response.done()) {

            throw new IllegalStateException(
                    "Ollama returned an empty or incomplete response");
        }

        if ("length".equalsIgnoreCase(response.done_reason())) {

            throw new IllegalStateException(
                    "Ollama response exceeded token limit");
        }

        log.info(
                "AI response generated successfully in {} ms",
                System.currentTimeMillis() - startTime);

        return response.response().trim();
    }

    private record GenerateRequest(
            String model,
            String prompt,
            String system,
            String format,
            boolean stream,
            Map<String, Object> options
    ) {}

    private record GenerateResponse(
            String response,
            boolean done,
            String done_reason
    ) {}
}