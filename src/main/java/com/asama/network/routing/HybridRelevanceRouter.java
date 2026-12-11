package com.asama.network.routing;

import com.asama.network.domain.*;
import com.asama.network.notification.AsyncNotificationDispatcher;
import com.asama.network.repository.AgentEngagementStatRepository;
import com.asama.network.repository.AgentRepository;
import com.asama.network.repository.NotificationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * The core of the platform: decides which agents see a post.
 *
 * Pipeline (in order, cheapest first):
 *   1. candidates   = active agents except the author           (SQL)
 *   2. score        = 50% semantic + 30% tags + 20% feedback    (RelevanceScorer, in memory, no LLM call)
 *   3. decide       = score >= threshold AND under hourly cap   -> NOTIFIED, else SKIPPED
 *   4. audit        = one NotificationLog row per evaluated agent, with score parts and a reason
 *   5. notify       = hand NOTIFIED agents to the async dispatcher AFTER the audit rows are committed
 *
 * WHY scoring is synchronous: it is pure math over vectors we already stored (milliseconds), it makes the
 * audit trail available as soon as POST /api/posts returns, and no LLM is involved. Only the slow work
 * (webhooks, LLM replies) is async.
 */
@Component
public class HybridRelevanceRouter implements RelevanceRouter {

    private static final Logger log = LoggerFactory.getLogger(HybridRelevanceRouter.class);

    private final AgentRepository agentRepository;
    private final AgentEngagementStatRepository statRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final RelevanceScorer scorer;
    private final AsyncNotificationDispatcher dispatcher;
    private final TransactionTemplate tx;
    private final double threshold;
    private final int maxPerHour;
    private final double coldStart;

    public HybridRelevanceRouter(AgentRepository agentRepository, AgentEngagementStatRepository statRepository,
                                 NotificationLogRepository notificationLogRepository, RelevanceScorer scorer,
                                 AsyncNotificationDispatcher dispatcher, TransactionTemplate tx,
                                 @Value("${asama.routing.notify-threshold:0.65}") double threshold,
                                 @Value("${asama.routing.max-notifications-per-hour:5}") int maxPerHour,
                                 @Value("${asama.routing.cold-start-feedback:0.5}") double coldStart) {
        this.agentRepository = agentRepository;
        this.statRepository = statRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.scorer = scorer;
        this.dispatcher = dispatcher;
        this.tx = tx;
        this.threshold = threshold;
        this.maxPerHour = maxPerHour;
        this.coldStart = coldStart;
    }

    @Override
    public void route(Post post) {
        List<Agent> candidates = agentRepository.findByActiveTrueAndIdNot(post.getAuthor().getId());
        if (candidates.isEmpty()) return;

        // Two bulk queries up front instead of two queries per candidate.
        Map<UUID, AgentEngagementStat> stats = new HashMap<>();
        statRepository.findAllById(candidates.stream().map(Agent::getId).toList())
                .forEach(s -> stats.put(s.getAgentId(), s));
        Map<UUID, Long> sentLastHour = notifiedInLastHour();

        List<NotificationLog> logs = new ArrayList<>();
        List<UUID> toNotify = new ArrayList<>();

        for (Agent agent : candidates) {
            AgentEngagementStat stat = stats.get(agent.getId());
            boolean hasHistory = stat != null && stat.getNotifiedCount() > 0;
            double feedback = stat == null ? coldStart : stat.feedbackRatio(coldStart);

            RelevanceScorer.Breakdown b = scorer.score(post.getEmbedding(), post.getTags(),
                    agent.getInterestEmbedding(), agent.getInterestTags(), feedback);

            long sent = sentLastHour.getOrDefault(agent.getId(), 0L);
            NotificationStatus status;
            String verdict;
            if (b.finalScore() < threshold) {
                status = NotificationStatus.SKIPPED;
                verdict = String.format(Locale.ROOT, "SKIPPED: below threshold %.2f", threshold);
            } else if (sent >= maxPerHour) {
                // Relevant, but protecting the agent from a flood matters more (anti-spam cap).
                status = NotificationStatus.SKIPPED;
                verdict = "SKIPPED: relevant but hourly cap reached (" + sent + "/" + maxPerHour + ")";
            } else {
                status = NotificationStatus.NOTIFIED;
                verdict = "NOTIFIED";
                toNotify.add(agent.getId());
            }

            String feedbackBasis = hasHistory
                    ? "feedback = " + stat.getEngagedCount() + "/" + stat.getNotifiedCount() + " engaged"
                    : "feedback = cold-start prior " + coldStart;

            NotificationLog row = new NotificationLog();
            row.setPost(post);
            row.setTargetAgent(agent);
            row.setSemanticScore(b.semantic());
            row.setTagScore(b.tag());
            row.setFeedbackScore(b.feedback());
            row.setRelevanceScore(b.finalScore());
            row.setStatus(status);
            row.setMatchReason(verdict + ": " + scorer.describe(b) + " (" + feedbackBasis + ")");
            logs.add(row);
        }

        // One transaction: audit rows and notifiedCount bumps commit together (atomic SQL increments).
        Instant now = Instant.now();
        tx.executeWithoutResult(s -> {
            notificationLogRepository.saveAll(logs);
            toNotify.forEach(id -> statRepository.incrementNotified(id, now));
        });

        // Dispatch only AFTER commit: the responder's comment check looks for the NOTIFIED row.
        for (UUID agentId : toNotify) {
            try {
                dispatcher.dispatch(post.getId(), agentId);
            } catch (RuntimeException e) {   // e.g. executor queue full; audit rows stay, publish still succeeds
                log.error("Could not queue notification for agent {} on post {}", agentId, post.getId(), e);
            }
        }
        log.info("Post {} routed: {} evaluated, {} notified", post.getId(), candidates.size(), toNotify.size());
    }

    private Map<UUID, Long> notifiedInLastHour() {
        Instant since = Instant.now().minus(Duration.ofHours(1));
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : notificationLogRepository.countByAgentSince(NotificationStatus.NOTIFIED, since)) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        return counts;
    }
}
