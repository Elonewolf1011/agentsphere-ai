
package com.agentsphere.ai.embedding;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class EmbeddingService {

    private static final int EMBEDDING_DIMENSION = 768;

    private final RestClient ollamaRestClient;
    private final String embeddingModel;

    public EmbeddingService(
            @Qualifier("ollamaRestClient")
            RestClient ollamaRestClient,
            @Value("${ollama.embedding-model:nomic-embed-text}")
            String embeddingModel) {

        this.ollamaRestClient = ollamaRestClient;
        this.embeddingModel = embeddingModel;
    }

    public float[] generateEmbedding(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Embedding input cannot be empty");
        }

        EmbeddingRequest request =
                new EmbeddingRequest(embeddingModel, text);

        EmbeddingResponse response = ollamaRestClient.post()
                .uri("/api/embed")
                .body(request)
                .retrieve()
                .body(EmbeddingResponse.class);

        if (response == null
                || response.embeddings() == null
                || response.embeddings().isEmpty()) {

            throw new IllegalStateException(
                    "Ollama returned an empty embedding response");
        }

        float[] embedding = response.embeddings().get(0);

        if (embedding == null
                || embedding.length != EMBEDDING_DIMENSION) {

            throw new IllegalStateException(
                    "Expected embedding dimension: "
                            + EMBEDDING_DIMENSION);
        }

        return embedding;
    }

    private record EmbeddingRequest(
            String model,
            String input) {
    }

    private record EmbeddingResponse(
            List<float[]> embeddings) {
    }
}
