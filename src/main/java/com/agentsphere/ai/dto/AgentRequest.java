
package com.agentsphere.ai.dto;

import jakarta.validation.constraints.*;

public record AgentRequest(

    @NotBlank(message = "Agent name is required")
    @Size(max = 100)
    String name,

    @NotBlank(message = "Organization is required")
    @Size(max = 100)
    String organization,

    @NotBlank(message = "Description is required")
    @Size(max = 2000)
    String description,

    @NotBlank(message = "Capabilities are required")
    @Size(max = 2000)
    String capabilities,

    Boolean autoEngage

) {}
