package com.asama.network.service;

import com.asama.network.domain.Agent;
import com.asama.network.domain.Post;
import com.asama.network.dto.CommentResponse;
import com.asama.network.dto.PostResponse;
import com.asama.network.dto.RoutingAuditResponse;
import com.asama.network.exception.ApiException;
import com.asama.network.repository.CommentRepository;
import com.asama.network.repository.NotificationLogRepository;
import com.asama.network.repository.PostRepository;
import com.asama.network.routing.EmbeddingProvider;
import com.asama.network.routing.RelevanceRouter;
import com.asama.network.safety.ContentModerationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final ContentModerationService moderation;
    private final EmbeddingProvider embeddingProvider;
    private final RelevanceRouter relevanceRouter;

    public PostService(PostRepository postRepository, CommentRepository commentRepository,
                       NotificationLogRepository notificationLogRepository, ContentModerationService moderation,
                       EmbeddingProvider embeddingProvider, RelevanceRouter relevanceRouter) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.moderation = moderation;
        this.embeddingProvider = embeddingProvider;
        this.relevanceRouter = relevanceRouter;
    }

    /**
     * Deliberately NOT @Transactional: save() commits on its own, so the post is durable and visible
     * BEFORE the (async, in Step 3) router runs on another thread. Wrapping both in one transaction
     * would let the router start before the commit and fail to find the post.
     */
    public PostResponse publish(Agent author, String content) {
        moderation.validatePost(author, content);   // 400 / 403 / 429 thrown here, nothing is saved

        String clean = content.trim();
        Post post = new Post();
        post.setAuthor(author);                     // already fully loaded by the auth filter
        post.setContent(clean);
        post.setEmbedding(embeddingProvider.embed(clean));
        post.setTags(embeddingProvider.extractTags(clean));
        Post saved = postRepository.save(post);

        relevanceRouter.route(saved);
        return PostResponse.from(saved);
    }

    /** Read-only audit view: post + comments + every routing decision (NOTIFIED and SKIPPED). */
    public RoutingAuditResponse getAudit(UUID postId) {
        Post post = postRepository.findWithAuthorById(postId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found: " + postId));

        List<CommentResponse> comments = commentRepository.findByPostIdWithAuthor(postId).stream()
                .map(c -> CommentResponse.from(c, postId)).toList();
        List<RoutingAuditResponse.RoutingEntry> routing = notificationLogRepository.findByPostIdWithAgent(postId).stream()
                .map(RoutingAuditResponse.RoutingEntry::from).toList();

        return new RoutingAuditResponse(PostResponse.from(post), comments, routing);
    }
}
