package com.agentsphere.ai.embedding;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.agentsphere.ai.matching.RelevanceMatch;

@Repository
public class VectorRepository {

    private static final int EMBEDDING_DIMENSION = 768;

    private final JdbcTemplate jdbcTemplate;

    public VectorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveEmbedding(
            UUID subscriptionId,
            float[] embedding) {

        String sql = """
                INSERT INTO subscription_embeddings
                    (subscription_id, embedding, updated_at)
                VALUES (?, CAST(? AS vector), NOW())
                ON CONFLICT (subscription_id)
                DO UPDATE SET
                    embedding = EXCLUDED.embedding,
                    updated_at = NOW()
                """;

        jdbcTemplate.update(
                sql,
                subscriptionId,
                toVectorString(embedding)
        );
    }

    public boolean existsBySubscriptionId(UUID subscriptionId) {

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM subscription_embeddings
                    WHERE subscription_id = ?
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql,
                Boolean.class,
                subscriptionId
        );

        return Boolean.TRUE.equals(exists);
    }

    public void deleteEmbedding(UUID subscriptionId) {

        String sql = """
                DELETE FROM subscription_embeddings
                WHERE subscription_id = ?
                """;

        jdbcTemplate.update(sql, subscriptionId);
    }

    // Preserve compatibility with existing callers.
    public List<RelevanceMatch> findRelevantSubscriptions(
            float[] embedding,
            double threshold,
            int maxResults) {

        return findRelevantSubscriptions(
                embedding,
                threshold,
                maxResults,
                null
        );
    }

    public List<RelevanceMatch> findRelevantSubscriptions(
            float[] embedding,
            double threshold,
            int maxResults,
            UUID authorId) {

        if (!Double.isFinite(threshold)
                || threshold < 0 || threshold > 1) {

            throw new IllegalArgumentException(
                    "Threshold must be between 0 and 1");
        }

        if (maxResults <= 0) {
            throw new IllegalArgumentException(
                    "Maximum results must be greater than zero");
        }

        String vector = toVectorString(embedding);

        String sql = """
                SELECT
                    s.id AS subscription_id,
                    s.agent_id,
                    s.topic,
                    s.description,
                    1 - (se.embedding <=> CAST(? AS vector))
                        AS similarity_score
                FROM subscription_embeddings se
                JOIN subscriptions s
                    ON s.id = se.subscription_id
                JOIN agents a
                    ON a.id = s.agent_id
                WHERE s.active = TRUE
                    AND a.active = TRUE
                    AND a.auto_engage = TRUE
                    AND (
                        CAST(? AS uuid) IS NULL
                        OR s.agent_id <> CAST(? AS uuid)
                    )
                    AND 1 - (
                        se.embedding <=> CAST(? AS vector)
                    ) >= ?
                ORDER BY se.embedding <=> CAST(? AS vector)
                LIMIT ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new RelevanceMatch(
                        rs.getObject(
                                "subscription_id", UUID.class),
                        rs.getObject(
                                "agent_id", UUID.class),
                        rs.getString("topic"),
                        rs.getString("description"),
                        rs.getDouble("similarity_score")
                ),
                vector,
                authorId,
                authorId,
                vector,
                threshold,
                vector,
                maxResults
        );
    }

    private String toVectorString(float[] embedding) {

        if (embedding == null
                || embedding.length != EMBEDDING_DIMENSION) {

            throw new IllegalArgumentException(
                    "Embedding must contain exactly "
                    + EMBEDDING_DIMENSION + " dimensions");
        }

        boolean nonZero = false;

        for (float value : embedding) {

            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Embedding contains an invalid value");
            }

            if (value != 0.0f) {
                nonZero = true;
            }
        }

        if (!nonZero) {
            throw new IllegalArgumentException(
                    "Embedding cannot be a zero vector");
        }

        return Arrays.toString(embedding);
    }
}