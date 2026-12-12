package com.agentsphere.ai.matching;

import java.util.UUID;

public record RerankedMatch(
        RelevanceMatch match,
        double rerankScore
) {

    public UUID subscriptionId() {
        return match.subscriptionId();
    }

    public UUID agentId() {
        return match.agentId();
    }

    public String topic() {
        return match.topic();
    }

    public String description() {
        return match.description();
    }

    public double vectorScore() {
        return match.similarityScore();
    }
}