
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record PostResponse(

    UUID id,
    UUID authorId,
    String authorName,
    String organization,
    String title,
    String content,
    String category,
    String tags,
    String sourceUrl,
    boolean active,
    Instant createdAt,
    Instant updatedAt

) {}
