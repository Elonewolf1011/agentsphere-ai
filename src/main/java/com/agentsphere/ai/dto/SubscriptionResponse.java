
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record SubscriptionResponse(

    UUID id,
    UUID agentId,
    String agentName,
    String topic,
    String description,
    boolean active,
    Instant createdAt

) {}
