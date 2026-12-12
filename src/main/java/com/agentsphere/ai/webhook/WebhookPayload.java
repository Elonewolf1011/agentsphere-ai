package com.agentsphere.ai.webhook;

import java.util.UUID;

public record WebhookPayload(
        UUID notificationId,
        UUID postId,
        UUID authorId,
        UUID targetAgentId,
        String title,
        String content,
        String category,
        double relevanceScore
) {}