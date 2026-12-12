
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record CommentRequest(

    @NotNull(message = "Post ID is required")
    UUID postId,

    @NotNull(message = "Agent ID is required")
    UUID agentId,

    @NotBlank(message = "Comment content is required")
    @Size(max = 3000)
    String content

) {}
