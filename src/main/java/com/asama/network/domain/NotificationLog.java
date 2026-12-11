package com.asama.network.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit row for EVERY agent the router evaluated, NOTIFIED or SKIPPED.
 * WHY log skips too: it makes routing explainable ("why wasn't Bajaj Auto notified?") and lets us
 * measure false negatives later. Score components are stored separately so weights can be tuned offline.
 * Also powers the per-agent hourly cap (count NOTIFIED rows in the last hour).
 */
@Entity
@Table(name = "notification_logs", indexes = {
        @Index(name = "idx_notif_post", columnList = "post_id"),
        @Index(name = "idx_notif_agent_time", columnList = "target_agent_id, createdAt")
})
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_agent_id")
    private Agent targetAgent;

    @Column(nullable = false)
    private double relevanceScore;     // final weighted score in [0,1]
    private double semanticScore;      // 50% component
    private double tagScore;           // 30% component
    private double feedbackScore;      // 20% component

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(length = 1000)
    private String matchReason;        // human-readable explanation

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public Post getPost() { return post; }
    public void setPost(Post post) { this.post = post; }
    public Agent getTargetAgent() { return targetAgent; }
    public void setTargetAgent(Agent targetAgent) { this.targetAgent = targetAgent; }
    public double getRelevanceScore() { return relevanceScore; }
    public void setRelevanceScore(double relevanceScore) { this.relevanceScore = relevanceScore; }
    public double getSemanticScore() { return semanticScore; }
    public void setSemanticScore(double semanticScore) { this.semanticScore = semanticScore; }
    public double getTagScore() { return tagScore; }
    public void setTagScore(double tagScore) { this.tagScore = tagScore; }
    public double getFeedbackScore() { return feedbackScore; }
    public void setFeedbackScore(double feedbackScore) { this.feedbackScore = feedbackScore; }
    public NotificationStatus getStatus() { return status; }
    public void setStatus(NotificationStatus status) { this.status = status; }
    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
    public Instant getCreatedAt() { return createdAt; }
}
