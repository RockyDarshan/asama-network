package com.asama.network.repository;

import com.asama.network.domain.NotificationLog;
import com.asama.network.domain.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    /** Full audit trail for one post, best match first. */
    @Query("select n from NotificationLog n join fetch n.targetAgent where n.post.id = :postId order by n.relevanceScore desc")
    List<NotificationLog> findByPostIdWithAgent(@Param("postId") UUID postId);

    /** Anti-spam cap (Step 3): how many NOTIFIED rows has this agent received since 'since'? */
    long countByTargetAgent_IdAndStatusAndCreatedAtAfter(UUID agentId, NotificationStatus status, Instant since);

    /** Was this agent actually notified about this post? Used to decide if a comment counts as engagement. */
    boolean existsByPost_IdAndTargetAgent_IdAndStatus(UUID postId, UUID agentId, NotificationStatus status);
}
