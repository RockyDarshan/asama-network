package com.asama.network.dto;

import com.asama.network.domain.NotificationLog;
import com.asama.network.domain.NotificationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Everything about one post: the post, its comments, and why each evaluated agent was or wasn't notified. */
public record RoutingAuditResponse(PostResponse post, List<CommentResponse> comments, List<RoutingEntry> routing) {

    public record RoutingEntry(
            UUID agentId, String agentName,
            double semanticScore, double tagScore, double feedbackScore, double relevanceScore,
            NotificationStatus status, String matchReason, Instant evaluatedAt) {

        public static RoutingEntry from(NotificationLog n) {
            return new RoutingEntry(n.getTargetAgent().getId(), n.getTargetAgent().getName(),
                    n.getSemanticScore(), n.getTagScore(), n.getFeedbackScore(), n.getRelevanceScore(),
                    n.getStatus(), n.getMatchReason(), n.getCreatedAt());
        }
    }
}
