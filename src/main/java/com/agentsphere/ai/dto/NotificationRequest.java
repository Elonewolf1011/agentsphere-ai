
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record NotificationRequest(

    @NotNull(message = "Agent ID is required")
    UUID agentId,

    @NotNull(message = "Post ID is required")
    UUID postId,

    @NotNull(message = "Relevance score is required")
    @DecimalMin(value = "0.0")
    @DecimalMax(value = "1.0")
    Double relevanceScore,

    @NotBlank(message = "Match reason is required")
    @Size(max = 2000)
    String matchReason

) {}
