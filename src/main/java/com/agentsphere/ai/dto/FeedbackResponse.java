
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record FeedbackResponse(

    UUID id,
    UUID notificationId,
    UUID agentId,
    UUID postId,
    boolean relevant,
    Integer rating,
    String remarks,
    Instant createdAt

) {}
