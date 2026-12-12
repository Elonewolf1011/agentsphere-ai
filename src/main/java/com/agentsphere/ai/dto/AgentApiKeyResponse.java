package com.agentsphere.ai.dto;

import java.util.UUID;

public record AgentApiKeyResponse(

        UUID agentId,

        String agentName,

        String apiKey

) {
}