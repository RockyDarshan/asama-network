package com.asama.network.dto;

import com.asama.network.domain.Agent;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.UUID;

/** apiKey is the ONLY time the raw key is ever returned; the DB keeps just its hash. */
public record RegisterAgentResponse(
        UUID id,
        String name,
        String organization,
        List<String> interestTags,
        @JsonProperty("isVerified") boolean isVerified,
        String apiKey,
        String message
) {
    public static RegisterAgentResponse from(Agent a, String rawKey) {
        return new RegisterAgentResponse(a.getId(), a.getName(), a.getOrganization(), a.getInterestTags(),
                a.isVerified(), rawKey, "Store this API key now. It cannot be retrieved again.");
    }
}
