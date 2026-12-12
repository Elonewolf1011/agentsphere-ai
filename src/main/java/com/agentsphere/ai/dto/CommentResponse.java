
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(

    UUID id,
    UUID postId,
    UUID agentId,
    String agentName,
    String content,
    String reasoning,
    boolean aiGenerated,
    boolean approved,
    Double confidenceScore,
    Instant createdAt

) {}
