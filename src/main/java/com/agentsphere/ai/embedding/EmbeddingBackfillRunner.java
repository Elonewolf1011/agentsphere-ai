
package com.agentsphere.ai.embedding;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.agentsphere.ai.entity.Subscription;
import com.agentsphere.ai.repository.SubscriptionRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class EmbeddingBackfillRunner implements CommandLineRunner {

    private static final Logger log =
            LoggerFactory.getLogger(EmbeddingBackfillRunner.class);

    private final SubscriptionRepository subscriptionRepository;
    private final EmbeddingService embeddingService;
    private final VectorRepository vectorRepository;

    @Override
    public void run(String... args) {

        log.info("Starting subscription embedding backfill");

        List<Subscription> subscriptions =
                subscriptionRepository.findByActiveTrue();

        int generated = 0;
        int skipped = 0;
        int failed = 0;

        for (Subscription subscription : subscriptions) {

            try {

                if (vectorRepository.existsBySubscriptionId(
                        subscription.getId())) {

                    skipped++;
                    continue;
                }

                String text = buildEmbeddingText(
                        subscription.getTopic(),
                        subscription.getDescription()
                );

                float[] embedding =
                        embeddingService.generateEmbedding(text);

                vectorRepository.saveEmbedding(
                        subscription.getId(),
                        embedding
                );

                generated++;

                log.info(
                        "Embedding generated for subscription: {}",
                        subscription.getTopic()
                );

            } catch (Exception exception) {

                failed++;

                log.error(
                        "Failed to generate embedding for subscription: {}",
                        subscription.getId(),
                        exception
                );
            }
        }

        log.info(
                "Embedding backfill completed. "
                + "Generated: {}, Skipped: {}, Failed: {}",
                generated,
                skipped,
                failed
        );
    }

    private String buildEmbeddingText(
            String topic,
            String description) {

        StringBuilder text = new StringBuilder();

        text.append("Topic: ").append(topic);

        if (description != null && !description.isBlank()) {

            text.append("\nDescription: ")
                    .append(description.trim());
        }

        return text.toString();
    }
}
