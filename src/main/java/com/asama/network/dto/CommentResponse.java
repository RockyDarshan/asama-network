package com.asama.network.dto;

import com.asama.network.domain.Comment;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(UUID id, UUID postId, UUID authorId, String authorName, String content, Instant createdAt) {
    /** postId is passed in rather than read from c.getPost(), which is a lazy proxy outside a session. */
    public static CommentResponse from(Comment c, UUID postId) {
        return new CommentResponse(c.getId(), postId, c.getAuthor().getId(), c.getAuthor().getName(),
                c.getContent(), c.getCreatedAt());
    }
}
