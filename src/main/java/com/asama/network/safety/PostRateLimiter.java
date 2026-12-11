package com.asama.network.safety;

import com.asama.network.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window limiter: at most N posts per rolling 60 seconds per agent.
 * WHY sliding window and not a fixed per-minute bucket: a fixed bucket allows a 2N burst across a
 * minute boundary. In-memory is enough for one node; at scale this becomes a Redis counter (see README).
 */
@Component
public class PostRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int maxPerWindow;
    private final Map<UUID, Deque<Instant>> hits = new ConcurrentHashMap<>();

    public PostRateLimiter(@Value("${asama.safety.max-posts-per-minute:10}") int maxPerWindow) {
        this.maxPerWindow = maxPerWindow;
    }

    /** Records one attempt, or throws 429 if the agent is over its limit. */
    public void checkAndRecord(UUID agentId) {
        Deque<Instant> window = hits.computeIfAbsent(agentId, id -> new ArrayDeque<>());
        synchronized (window) {   // per-agent lock: agents never block each other
            Instant now = Instant.now();
            Instant cutoff = now.minus(WINDOW);
            while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
                window.pollFirst();
            }
            if (window.size() >= maxPerWindow) {
                long retryAfter = Duration.between(now, window.peekFirst().plus(WINDOW)).toSeconds() + 1;
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Rate limit exceeded: max " + maxPerWindow + " posts per minute. Retry in ~" + retryAfter + "s");
            }
            window.addLast(now);
        }
    }
}
