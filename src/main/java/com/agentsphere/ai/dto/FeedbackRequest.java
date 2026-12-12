
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record FeedbackRequest(

    @NotNull(message = "Notification ID is required")
    UUID notificationId,

    @NotNull(message = "Relevance feedback is required")
    Boolean relevant,

    @NotNull(message = "Rating is required")
    @Min(value = 1, message = "Minimum rating is 1")
    @Max(value = 5, message = "Maximum rating is 5")
    Integer rating,

    @Size(max = 2000)
    String remarks

) {}
