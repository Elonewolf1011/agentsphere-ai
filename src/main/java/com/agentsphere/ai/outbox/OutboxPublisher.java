package com.agentsphere.ai.outbox;

import com.agentsphere.ai.messaging.RedisStreamPublisher;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxPublisher.class);

    private static final int MAX_ATTEMPTS = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final RedisStreamPublisher redisStreamPublisher;

    @Scheduled(
            fixedDelayString = "${agentsphere.messaging.publish-interval-ms:2000}",
            initialDelay = 5000
    )
    @Transactional
    public void publishPendingEvents() {

        List<OutboxEvent> events =
                outboxEventRepository.findPendingEventsForUpdate();

        if (events.isEmpty()) {
            return;
        }

        log.info("Found {} pending outbox events", events.size());

        for (OutboxEvent event : events) {

            try {

                event.setAttempts(event.getAttempts() + 1);

                redisStreamPublisher.publish(event);

                event.setStatus("PUBLISHED");
                event.setPublishedAt(Instant.now());
                event.setLastError(null);

                log.info(
                        "Outbox event published successfully: {}",
                        event.getId()
                );

            } catch (Exception exception) {

                handleFailure(event, exception);

            }

            outboxEventRepository.save(event);
        }
    }

    private void handleFailure(
            OutboxEvent event,
            Exception exception) {

        int attempts = event.getAttempts();

        // Store the exception type rather than sensitive error details.
        event.setLastError(
                exception.getClass().getSimpleName());

        if (attempts >= MAX_ATTEMPTS) {

            event.setStatus("FAILED");

            log.error(
                    "Outbox event {} failed after {} attempts",
                    event.getId(),
                    attempts
            );

            return;
        }

        long delaySeconds = Math.min(
                300L,
                5L * (1L << (attempts - 1))
        );

        event.setStatus("PENDING");

        event.setNextAttemptAt(
                Instant.now().plusSeconds(delaySeconds));

        log.warn(
                "Outbox event {} failed. Attempt: {}. Retry in {} seconds",
                event.getId(),
                attempts,
                delaySeconds
        );
    }
}