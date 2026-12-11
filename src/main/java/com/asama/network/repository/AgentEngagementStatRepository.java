package com.asama.network.repository;

import com.asama.network.domain.AgentEngagementStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

/**
 * WHY atomic UPDATE ... SET x = x + 1 instead of load-modify-save:
 * several async workers can bump the same agent's counters at once; a SQL-level increment
 * can never lose an update, with no retry loop. Callers must be inside a transaction.
 */
public interface AgentEngagementStatRepository extends JpaRepository<AgentEngagementStat, UUID> {

    @Modifying
    @Query("update AgentEngagementStat s set s.engagedCount = s.engagedCount + 1 where s.agentId = :agentId")
    int incrementEngaged(@Param("agentId") UUID agentId);

    @Modifying
    @Query("update AgentEngagementStat s set s.notifiedCount = s.notifiedCount + 1, s.lastNotifiedAt = :now where s.agentId = :agentId")
    int incrementNotified(@Param("agentId") UUID agentId, @Param("now") Instant now);
}
