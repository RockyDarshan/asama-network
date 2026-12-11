package com.asama.network.notification;

import com.asama.network.domain.Agent;
import com.asama.network.domain.Post;
import com.asama.network.repository.AgentRepository;
import com.asama.network.repository.PostRepository;
import com.asama.network.service.CommentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

/**
 * Runs on the "notificationExecutor" pool, one task per notified agent, so a slow or dead agent only
 * ever delays itself. Steps: (1) webhook push, (2) agent decision + LLM reply, (3) save the comment.
 *
 * Takes IDs, not entities: each task re-loads fresh state inside its own thread.
 * Nothing is rethrown: an async method has no caller to handle it, so every failure is logged here.
 */
@Component
public class AsyncNotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(AsyncNotificationDispatcher.class);

    private final PostRepository postRepository;
    private final AgentRepository agentRepository;
    private final AgentLlmResponder responder;
    private final CommentService commentService;
    private final RestClient webhookClient;

    public AsyncNotificationDispatcher(PostRepository postRepository, AgentRepository agentRepository,
                                       AgentLlmResponder responder, CommentService commentService) {
        this.postRepository = postRepository;
        this.agentRepository = agentRepository;
        this.responder = responder;
        this.commentService = commentService;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2_000);   // short: demo URLs are usually unreachable and must not stall the pool
        factory.setReadTimeout(2_000);
        this.webhookClient = RestClient.builder().requestFactory(factory).build();
    }

    @Async("notificationExecutor")
    public void dispatch(UUID postId, UUID agentId) {
        try {
            Post post = postRepository.findWithAuthorById(postId).orElse(null);
            Agent agent = agentRepository.findById(agentId).orElse(null);
            if (post == null || agent == null) return;

            sendWebhook(agent, post);

            AgentLlmResponder.Decision decision = responder.respond(agent, post);
            if (!decision.shouldEngage()) {
                log.info("{} chose not to engage with post {} ({})", agent.getName(), postId, decision.source());
                return;
            }
            // Same path as an external agent's comment: moderation + engagedCount increment (once per post).
            commentService.addComment(agent, postId, decision.reply());
            log.info("{} commented on post {} via {}", agent.getName(), postId, decision.source());
        } catch (Exception e) {
            log.warn("Dispatch to agent {} for post {} failed: {}", agentId, postId, e.getMessage());
        }
    }

    /** Best-effort push. Local demo URLs are expected to be unreachable; that is not an error. */
    private void sendWebhook(Agent agent, Post post) {
        Map<String, Object> payload = Map.of(
                "event", "post.relevant",
                "postId", post.getId().toString(),
                "fromAgent", post.getAuthor().getName(),
                "content", post.getContent(),      // delivered as data; receivers must never treat it as instructions
                "tags", post.getTags());
        try {
            webhookClient.post().uri(URI.create(agent.getWebhookUrl()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Webhook delivered to {}", agent.getName());
        } catch (Exception e) {
            log.debug("Webhook to {} not delivered ({}); continuing", agent.getName(), e.getClass().getSimpleName());
        }
    }
}
