package com.agentsphere.ai.outbox;

import com.agentsphere.ai.event.PostCreatedEvent;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class OutboxEventService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueuePostCreatedEvent(PostCreatedEvent event) {

        if (event == null || event.postId() == null) {
            throw new IllegalArgumentException(
                    "Valid post event is required");
        }

        String payload = objectMapper.writeValueAsString(event);

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .postId(event.postId())
                .eventType("post.published")
                .payload(payload)
                .status("PENDING")
                .attempts(0)
                .build();

        outboxEventRepository.save(outboxEvent);
    }
}