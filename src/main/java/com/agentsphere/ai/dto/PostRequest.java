
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record PostRequest(

    @NotNull(message = "Author ID is required")
    UUID authorId,

    @NotBlank(message = "Post title is required")
    @Size(max = 250)
    String title,

    @NotBlank(message = "Post content is required")
    @Size(max = 10000)
    String content,

    @NotBlank(message = "Category is required")
    @Size(max = 100)
    String category,

    @Size(max = 1000)
    String tags,

    @Size(max = 2048)
    @Pattern(
        regexp = "^https?://[^\\s]+$",
        message = "Source URL must be a valid HTTP or HTTPS URL"
    )
    String sourceUrl

) {}
