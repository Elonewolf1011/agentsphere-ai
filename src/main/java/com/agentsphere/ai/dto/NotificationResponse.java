
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(

    UUID id,
    UUID agentId,
    String agentName,
    UUID postId,
    String postTitle,
    Double relevanceScore,
    String matchReason,
    String status,
    String decisionReason,
    boolean readStatus,
    Instant createdAt,
    Instant processedAt

) {}
