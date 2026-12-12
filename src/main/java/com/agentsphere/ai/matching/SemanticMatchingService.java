package com.agentsphere.ai.matching;

import com.agentsphere.ai.embedding.EmbeddingService;
import com.agentsphere.ai.embedding.VectorRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class SemanticMatchingService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    SemanticMatchingService.class);

    private final EmbeddingService embeddingService;
    private final VectorRepository vectorRepository;

    private final double threshold;
    private final int maxResults;

    public SemanticMatchingService(
            EmbeddingService embeddingService,
            VectorRepository vectorRepository,

            @Value("${agentsphere.matching.threshold:0.65}")
            double threshold,

            @Value("${agentsphere.matching.max-results:50}")
            int maxResults) {

        this.embeddingService = embeddingService;
        this.vectorRepository = vectorRepository;
        this.threshold = threshold;
        this.maxResults = maxResults;
    }

    public List<RelevanceMatch> findRelevantSubscriptions(
            String content) {

        return findRelevantSubscriptions(content, null);
    }

    public List<RelevanceMatch> findRelevantSubscriptions(
            String content,
            UUID authorId) {

        if (content == null || content.isBlank()) {

            throw new IllegalArgumentException(
                    "Matching content cannot be empty");
        }

        long embeddingStart = System.nanoTime();

        float[] embedding =
                embeddingService.generateEmbedding(
                        content.trim());

        long embeddingDuration =
                (System.nanoTime() - embeddingStart)
                        / 1_000_000;

        long vectorStart = System.nanoTime();

        List<RelevanceMatch> matches =
                vectorRepository.findRelevantSubscriptions(
                        embedding,
                        threshold,
                        maxResults,
                        authorId
                );

        long vectorDuration =
                (System.nanoTime() - vectorStart)
                        / 1_000_000;

        log.info(
                "Semantic matching completed. "
                + "Embedding: {} ms, Vector search: {} ms, "
                + "Candidates: {}",
                embeddingDuration,
                vectorDuration,
                matches.size()
        );

        return matches;
    }
}