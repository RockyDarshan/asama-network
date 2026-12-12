package com.asama.network.dto;

import java.util.List;
import java.util.UUID;

/** One-screen summary of the Diwali scenario: who was notified, why, and what they replied. */
public record DemoResponse(
        String scenario,
        String mode,                      // "zero-key local fallback" or "gemini"
        UUID postId,
        String postContent,
        String routingAuditUrl,
        double notifyThreshold,
        List<String> notifiedAgents,
        List<String> skippedAgents,
        List<RoutingAuditResponse.RoutingEntry> routing,   // full score breakdown for every evaluated agent
        List<CommentResponse> comments,
        List<String> notes) {}
