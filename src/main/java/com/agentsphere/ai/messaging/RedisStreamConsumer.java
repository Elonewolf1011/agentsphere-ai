package com.agentsphere.ai.messaging;

import com.agentsphere.ai.event.PostCreatedEvent;
import com.agentsphere.ai.event.PostCreatedEventListener;
import com.agentsphere.ai.repository.PostRepository;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RedisStreamConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(RedisStreamConsumer.class);

    private static final String STREAM_KEY =
            RedisStreamPublisher.STREAM_KEY;

    private static final String GROUP_NAME =
            "agentsphere-workers";

    private static final String CONSUMER_NAME =
            "agentsphere-worker-1";

    private static final String DEAD_LETTER_STREAM =
            "agentsphere:dead-letter-events";

    private static final String RETRY_PREFIX =
            "agentsphere:consumer-retry:";

    private static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PostCreatedEventListener eventListener;
    private final ProcessedEventRepository processedEventRepository;
    private final PostRepository postRepository;

    private boolean initialized = false;

    private void initializeConsumerGroup() {

        if (initialized) {
            return;
        }

        try {

            redisTemplate.opsForStream().createGroup(
                    STREAM_KEY,
                    ReadOffset.from("0-0"),
                    GROUP_NAME
            );

            initialized = true;

            log.info(
                    "Redis consumer group created: {}",
                    GROUP_NAME);

        } catch (Exception exception) {

            if (isExistingGroup(exception)) {
                initialized = true;
            } else {
                throw exception;
            }
        }
    }

    @Scheduled(
            fixedDelayString =
                    "${agentsphere.messaging.consume-interval-ms:2000}",
            initialDelay = 7000
    )
    public void consumeEvents() {

        try {

            initializeConsumerGroup();

            // Recover pending messages whose retry delay has elapsed.
            List<MapRecord<String, Object, Object>> pending =
                    readEvents(ReadOffset.from("0"), 100);

            if (pending != null) {

                for (MapRecord<String, Object, Object> record : pending) {

                    if (isRetryDue(record)) {

                        processRecord(record);

                        // Process at most one pending event per poll.
                        break;
                    }
                }
            }

            // Continue accepting new events even when older
            // events are waiting for their retry delay.
            List<MapRecord<String, Object, Object>> records =
                    readEvents(ReadOffset.lastConsumed(), 1);

            if (records != null) {

                for (MapRecord<String, Object, Object> record : records) {
                    processRecord(record);
                }
            }

        } catch (Exception exception) {

            initialized = false;

            log.error(
                    "Redis consumer polling failed",
                    exception
            );
        }
    }

    private List<MapRecord<String, Object, Object>> readEvents(
            ReadOffset offset,
            long count) {

        return redisTemplate.opsForStream().read(
                Consumer.from(GROUP_NAME, CONSUMER_NAME),
                StreamReadOptions.empty().count(count),
                StreamOffset.create(STREAM_KEY, offset)
        );
    }

    private boolean isRetryDue(
            MapRecord<String, Object, Object> record) {

        Object nextAttempt = redisTemplate.opsForHash()
                .get(retryKey(record), "nextAttemptAt");

        return nextAttempt == null
                || System.currentTimeMillis()
                >= Long.parseLong(nextAttempt.toString());
    }

    private void processRecord(
            MapRecord<String, Object, Object> record) {

        String retryKey = retryKey(record);

        Object previousAttempts = redisTemplate.opsForHash()
                .get(retryKey, "attempts");

        long attempts = previousAttempts == null
                ? 0
                : Long.parseLong(previousAttempts.toString());

        try {

            UUID eventId = UUID.fromString(
                    requiredField(record, "eventId"));

            // Duplicate events must never repeat engagement.
            if (processedEventRepository.existsById(eventId)) {

                acknowledge(record);

                log.info("Duplicate event skipped: {}", eventId);

                return;
            }

            if (attempts >= MAX_ATTEMPTS) {

                moveToDeadLetter(
                        record,
                        attempts,
                        "Retry limit exhausted");

                return;
            }

            attempts = redisTemplate.opsForHash()
                    .increment(retryKey, "attempts", 1);

            String eventType =
                    requiredField(record, "eventType");

            if (!"post.published".equals(eventType)) {
                throw new IllegalArgumentException(
                        "Unsupported event type");
            }

            String payload =
                    requiredField(record, "payload");

            PostCreatedEvent event =
                    objectMapper.readValue(
                            payload,
                            PostCreatedEvent.class
                    );

            UUID messagePostId = UUID.fromString(
                    requiredField(record, "postId"));

            if (!messagePostId.equals(event.postId())
                    || event.authorId() == null) {

                throw new IllegalArgumentException(
                        "Invalid event payload");
            }

            boolean activePost = postRepository
                    .findById(event.postId())
                    .map(post -> post.isActive())
                    .orElse(false);

            if (activePost) {

                eventListener.handlePostCreated(event);

            } else {

                log.info(
                        "Inactive or missing post skipped: {}",
                        event.postId());
            }

            ProcessedEvent processedEvent =
                    ProcessedEvent.builder()
                            .eventId(eventId)
                            .postId(event.postId())
                            .build();

            processedEventRepository.saveAndFlush(processedEvent);

            acknowledge(record);

            log.info(
                    "Redis event completed: {}, attempts: {}",
                    eventId,
                    attempts
            );

        } catch (Exception exception) {

            handleFailure(record, attempts, exception);
        }
    }

    private void handleFailure(
            MapRecord<String, Object, Object> record,
            long attempts,
            Exception exception) {

        String error = exception.getClass().getSimpleName();

        log.error(
                "Event processing failed. Record: {}, Attempt: {}",
                record.getId().getValue(),
                attempts,
                exception
        );

        // Malformed event data cannot be repaired by retrying.
        if (exception instanceof IllegalArgumentException
                || attempts >= MAX_ATTEMPTS) {

            moveToDeadLetter(record, attempts, error);

            return;
        }

        long delaySeconds = Math.min(
                300L,
                5L * (1L << Math.max(0L, attempts - 1))
        );

        long nextAttemptAt =
                System.currentTimeMillis()
                + delaySeconds * 1000L;

        redisTemplate.opsForHash().put(
                retryKey(record),
                "nextAttemptAt",
                Long.toString(nextAttemptAt)
        );

        redisTemplate.opsForHash().put(
                retryKey(record),
                "lastError",
                error
        );

        log.warn(
                "Consumer retry scheduled. Record: {}, Delay: {}s",
                record.getId().getValue(),
                delaySeconds
        );
    }

    private void moveToDeadLetter(
            MapRecord<String, Object, Object> record,
            long attempts,
            String error) {

        // Atomically store the failed event and acknowledge
        // the original Redis message.
        String lua = """
                local pending = redis.call(
                    'XPENDING', KEYS[1], ARGV[1],
                    ARGV[2], ARGV[2], 1
                )

                if #pending == 0 then
                    return 0
                end

                redis.call(
                    'XADD', KEYS[2], '*',
                    'originalRecordId', ARGV[2],
                    'eventId', ARGV[3],
                    'postId', ARGV[4],
                    'eventType', ARGV[5],
                    'payload', ARGV[6],
                    'attempts', ARGV[7],
                    'error', ARGV[8],
                    'failedAt', ARGV[9]
                )

                redis.call(
                    'XACK', KEYS[1], ARGV[1], ARGV[2]
                )

                redis.call('DEL', KEYS[3])

                return 1
                """;

        DefaultRedisScript<Long> script =
                new DefaultRedisScript<>(lua, Long.class);

        Long result = redisTemplate.execute(
                script,
                List.of(
                        STREAM_KEY,
                        DEAD_LETTER_STREAM,
                        retryKey(record)
                ),
                GROUP_NAME,
                record.getId().getValue(),
                optionalField(record, "eventId"),
                optionalField(record, "postId"),
                optionalField(record, "eventType"),
                optionalField(record, "payload"),
                Long.toString(attempts),
                error,
                java.time.Instant.now().toString()
        );

        log.warn(
                "Dead-letter transfer. Record: {}, Result: {}",
                record.getId().getValue(),
                result
        );
    }

    private String retryKey(
            MapRecord<String, Object, Object> record) {

        return RETRY_PREFIX + record.getId().getValue();
    }

    private String requiredField(
            MapRecord<String, Object, Object> record,
            String field) {

        Object value = record.getValue().get(field);

        if (value == null || value.toString().isBlank()) {

            throw new IllegalArgumentException(
                    "Missing event field: " + field);
        }

        return value.toString();
    }

    private String optionalField(
            MapRecord<String, Object, Object> record,
            String field) {

        Object value = record.getValue().get(field);

        return value == null ? "" : value.toString();
    }

    private void acknowledge(
            MapRecord<String, Object, Object> record) {

        redisTemplate.opsForStream().acknowledge(
                STREAM_KEY,
                GROUP_NAME,
                record.getId()
        );

        redisTemplate.delete(retryKey(record));
    }

    private boolean isExistingGroup(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current.getMessage() != null
                    && current.getMessage().contains("BUSYGROUP")) {

                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}