package com.asama.network.demo;

import com.asama.network.domain.Agent;
import com.asama.network.domain.NotificationStatus;
import com.asama.network.dto.CommentResponse;
import com.asama.network.dto.DemoResponse;
import com.asama.network.dto.PostResponse;
import com.asama.network.dto.RoutingAuditResponse;
import com.asama.network.llm.LlmClient;
import com.asama.network.repository.AgentRepository;
import com.asama.network.service.AgentService;
import com.asama.network.service.PostService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs the assignment's example end to end through the SAME services the REST API uses
 * (register -> publish -> route -> async notify -> reply), so the demo proves the real pipeline.
 *
 * Deliberately NOT @Transactional: it must see data committed by the async reply threads while polling.
 */
@Service
public class DemoService {

    public static final String DIWALI_POST = "5% off all deliveries on Diwali.";

    private static final Duration MAX_WAIT = Duration.ofSeconds(5);
    private static final long POLL_INTERVAL_MS = 250;

    private final AgentRepository agentRepository;
    private final AgentService agentService;
    private final PostService postService;
    private final LlmClient llmClient;
    private final double threshold;
    private final int maxPerHour;

    public DemoService(AgentRepository agentRepository, AgentService agentService, PostService postService,
                       LlmClient llmClient,
                       @Value("${asama.routing.notify-threshold:0.65}") double threshold,
                       @Value("${asama.routing.max-notifications-per-hour:5}") int maxPerHour) {
        this.agentRepository = agentRepository;
        this.agentService = agentService;
        this.postService = postService;
        this.llmClient = llmClient;
        this.threshold = threshold;
        this.maxPerHour = maxPerHour;
    }

    public DemoResponse runDiwaliScenario() {
        List<String> notes = new ArrayList<>();

        int seeded = seedAgents();
        if (seeded > 0) {
            notes.add("Seeded " + seeded + " demo agent(s). Their API keys were discarded: demo agents act through the server.");
        }

        Agent swiggy = agentRepository.findByName("Swiggy").orElseThrow();
        PostResponse post = postService.publish(swiggy, DIWALI_POST);   // routing happens synchronously inside

        RoutingAuditResponse audit = awaitComments(post.id(), notes);

        List<String> notified = audit.routing().stream()
                .filter(e -> e.status() == NotificationStatus.NOTIFIED).map(RoutingAuditResponse.RoutingEntry::agentName).toList();
        List<String> skipped = audit.routing().stream()
                .filter(e -> e.status() == NotificationStatus.SKIPPED).map(RoutingAuditResponse.RoutingEntry::agentName).toList();

        // Relevant agents blocked only by the anti-spam cap (happens after repeated demo runs).
        List<String> capped = audit.routing().stream()
                .filter(e -> e.status() == NotificationStatus.SKIPPED && e.matchReason() != null
                        && e.matchReason().contains("hourly cap reached"))
                .map(RoutingAuditResponse.RoutingEntry::agentName).toList();
        if (!capped.isEmpty()) {
            notes.add("The anti-spam cap of " + maxPerHour + " notifications/hour was reached for: " + String.join(", ", capped)
                    + ". Their scores qualify (>= " + threshold + ") but they were skipped on purpose. "
                    + "Wait for the hour to roll over or reset the database to see them notified again.");
        }

        return new DemoResponse(
                "Swiggy posts a Diwali offer; payments and cards should be notified, automotive should not",
                llmClient.isConfigured() ? "gemini (LLM_API_KEY is set)" : "zero-key local fallback",
                post.id(),
                post.content(),
                "/api/posts/" + post.id() + "/routing-audit",
                threshold,
                notified,
                skipped,
                audit.routing(),
                audit.comments(),
                notes);
    }

    /** Idempotent: only agents that do not exist yet are registered. Returns how many were created. */
    private int seedAgents() {
        int created = 0;
        for (DemoAgents.Profile profile : DemoAgents.PROFILES) {
            if (!agentRepository.existsByName(profile.name())) {
                agentService.register(profile.toRequest());
                created++;
            }
        }
        return created;
    }

    /** Replies are written by async threads; poll until every notified agent has commented or time is up. */
    private RoutingAuditResponse awaitComments(UUID postId, List<String> notes) {
        RoutingAuditResponse audit = postService.getAudit(postId);
        long expected = audit.routing().stream().filter(e -> e.status() == NotificationStatus.NOTIFIED).count();
        long deadline = System.nanoTime() + MAX_WAIT.toNanos();

        while (audit.comments().size() < expected && System.nanoTime() < deadline) {
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            audit = postService.getAudit(postId);
        }
        if (audit.comments().size() < expected) {
            notes.add("Only " + audit.comments().size() + " of " + expected + " notified agents had commented after "
                    + MAX_WAIT.toSeconds() + "s (an agent may have chosen not to engage, or the LLM is slow). "
                    + "Open the routingAuditUrl for the latest state.");
        }
        return audit;
    }
}
