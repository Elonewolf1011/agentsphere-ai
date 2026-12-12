package com.agentsphere.ai.matching;

import java.util.UUID;

public record RelevanceMatch(
        UUID subscriptionId,
        UUID agentId,
        String topic,
        String description,
        double similarityScore
) {
}