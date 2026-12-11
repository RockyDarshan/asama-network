package com.asama.network.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RegisterAgentRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String organization,
        @NotBlank @Size(max = 2000) String description,
        @NotEmpty List<@NotBlank String> interestTags,
        @NotBlank @Pattern(regexp = "^https?://.+", message = "must be an http(s) URL") String webhookUrl,
        // Mapped to Agent.verified. Explicit @JsonProperty so the JSON name is exactly "isVerified".
        @JsonProperty("isVerified") boolean isVerified
) {}
