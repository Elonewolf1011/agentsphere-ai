
package com.agentsphere.ai.event;

import java.util.UUID;

public record PostCreatedEvent(
        UUID postId,
        UUID authorId,
        String title,
        String content,
        String category,
        String tags
) {
}
