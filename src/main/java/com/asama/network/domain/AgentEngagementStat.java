package com.asama.network.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Closed-loop feedback: one row per agent, counters only.
 * WHY a separate table from Agent: it is written on every notification/comment (hot path),
 * while Agent is mostly read-only profile data. Keeping them apart avoids write contention on profiles.
 */
@Entity
@Table(name = "agent_engagement_stats")
public class AgentEngagementStat {

    @Id
    private UUID agentId;              // shares the agent's id; no extra surrogate key needed

    @Column(nullable = false)
    private long notifiedCount;

    @Column(nullable = false)
    private long engagedCount;

    private Instant lastNotifiedAt;    // used for cooldown checks

    @Version
    private long version;              // optimistic lock: concurrent async workers must not lose increments

    protected AgentEngagementStat() {}

    public AgentEngagementStat(UUID agentId) { this.agentId = agentId; }

    /**
     * Feedback score in [0,1]. Cold-start agents get a neutral prior so they are not starved of
     * exposure; after that it is engagedCount / notifiedCount (engage -> 1.0, ignore -> toward 0.0).
     */
    public double feedbackRatio(double coldStartPrior) {
        if (notifiedCount == 0) return coldStartPrior;
        return Math.min(1.0, (double) engagedCount / notifiedCount);
    }

    public void recordNotified() { notifiedCount++; lastNotifiedAt = Instant.now(); }
    public void recordEngaged() { engagedCount++; }

    public UUID getAgentId() { return agentId; }
    public long getNotifiedCount() { return notifiedCount; }
    public long getEngagedCount() { return engagedCount; }
    public Instant getLastNotifiedAt() { return lastNotifiedAt; }
}
