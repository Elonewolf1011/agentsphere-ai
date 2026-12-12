package com.agentsphere.ai.messaging;

import com.agentsphere.ai.outbox.OutboxEvent;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class RedisStreamPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(RedisStreamPublisher.class);

    public static final String STREAM_KEY =
            "agentsphere:post-events";

    private final StringRedisTemplate redisTemplate;

    public String publish(OutboxEvent event) {

        Map<String, String> message = Map.of(
                "eventId", event.getId().toString(),
                "postId", event.getPostId().toString(),
                "eventType", event.getEventType(),
                "payload", event.getPayload()
        );

        RecordId recordId = redisTemplate
                .opsForStream()
                .add(STREAM_KEY, message);

        if (recordId == null) {
            throw new IllegalStateException(
                    "Redis did not return a stream record ID");
        }

        log.info(
                "Event {} published to Redis Stream. Record ID: {}",
                event.getId(),
                recordId.getValue()
        );

        return recordId.getValue();
    }
}