
package com.agentsphere.ai.dto;

import java.time.Instant;
import java.util.UUID;

public record AgentResponse(

    UUID id,
    String name,
    String organization,
    String description,
    String capabilities,
    boolean active,
    boolean autoEngage,
    Instant createdAt,
    Instant updatedAt

) {}
