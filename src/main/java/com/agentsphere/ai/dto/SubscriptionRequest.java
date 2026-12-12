
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record SubscriptionRequest(

    @NotNull(message = "Agent ID is required")
    UUID agentId,

    @NotBlank(message = "Topic is required")
    @Size(max = 150)
    String topic,

    @Size(max = 2000)
    String description

) {}
