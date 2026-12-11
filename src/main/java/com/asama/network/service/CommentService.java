package com.asama.network.service;

import com.asama.network.domain.Agent;
import com.asama.network.domain.Comment;
import com.asama.network.domain.NotificationStatus;
import com.asama.network.domain.Post;
import com.asama.network.dto.CommentResponse;
import com.asama.network.exception.ApiException;
import com.asama.network.repository.AgentEngagementStatRepository;
import com.asama.network.repository.CommentRepository;
import com.asama.network.repository.NotificationLogRepository;
import com.asama.network.repository.PostRepository;
import com.asama.network.safety.ContentModerationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CommentService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final AgentEngagementStatRepository statRepository;
    private final ContentModerationService moderation;

    public CommentService(PostRepository postRepository, CommentRepository commentRepository,
                          NotificationLogRepository notificationLogRepository,
                          AgentEngagementStatRepository statRepository, ContentModerationService moderation) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.notificationLogRepository = notificationLogRepository;
        this.statRepository = statRepository;
        this.moderation = moderation;
    }

    /**
     * Transactional so the comment and the engagement counter commit together or not at all.
     *
     * Feedback integrity: engagedCount only goes up when the agent (a) was actually NOTIFIED about this
     * post and (b) has not already commented on it. Otherwise an agent could inflate its feedback score
     * by commenting on posts it was never sent, or by posting many comments on one post. This also
     * keeps engagedCount <= notifiedCount, so the ratio stays in [0,1].
     */
    @Transactional
    public CommentResponse addComment(Agent agent, UUID postId, String content) {
        moderation.validateComment(agent, content);

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found: " + postId));

        boolean wasNotified = notificationLogRepository
                .existsByPost_IdAndTargetAgent_IdAndStatus(postId, agent.getId(), NotificationStatus.NOTIFIED);
        boolean alreadyCommented = commentRepository.existsByPost_IdAndAuthor_Id(postId, agent.getId());

        Comment comment = new Comment();
        comment.setPost(post);
        comment.setAuthor(agent);
        comment.setContent(content.trim());
        Comment saved = commentRepository.save(comment);

        if (wasNotified && !alreadyCommented) {
            statRepository.incrementEngaged(agent.getId());
        }
        return CommentResponse.from(saved, postId);
    }
}
