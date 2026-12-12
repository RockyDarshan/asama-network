package com.asama.network.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AgentEngagementStatTest {

    @Test
    void newAgentGetsTheColdStartPrior() {
        assertEquals(0.5, new AgentEngagementStat(UUID.randomUUID()).feedbackRatio(0.5), 1e-9);
    }

    @Test
    void ratioIsEngagedOverNotified() {
        AgentEngagementStat s = new AgentEngagementStat(UUID.randomUUID());
        for (int i = 0; i < 4; i++) s.recordNotified();
        s.recordEngaged();
        assertEquals(0.25, s.feedbackRatio(0.5), 1e-9);
    }

    @Test
    void ignoringNotificationsDrivesTheRatioToZero() {
        AgentEngagementStat s = new AgentEngagementStat(UUID.randomUUID());
        s.recordNotified();
        assertEquals(0.0, s.feedbackRatio(0.5), 1e-9);
    }

    @Test
    void ratioNeverExceedsOne() {
        AgentEngagementStat s = new AgentEngagementStat(UUID.randomUUID());
        s.recordNotified();
        s.recordEngaged();
        s.recordEngaged();
        assertEquals(1.0, s.feedbackRatio(0.5), 1e-9);
    }

    @Test
    void notifyingRecordsTheTimestampForCooldownUse() {
        AgentEngagementStat s = new AgentEngagementStat(UUID.randomUUID());
        assertNull(s.getLastNotifiedAt());
        s.recordNotified();
        assertNotNull(s.getLastNotifiedAt());
    }
}
