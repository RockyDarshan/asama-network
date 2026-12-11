package com.asama.network.dto;

import com.asama.network.domain.Post;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PostResponse(UUID id, UUID authorId, String authorName, String content, List<String> tags, Instant createdAt) {
    /** The post's author must already be loaded (open-in-view is off). */
    public static PostResponse from(Post p) {
        return new PostResponse(p.getId(), p.getAuthor().getId(), p.getAuthor().getName(),
                p.getContent(), p.getTags(), p.getCreatedAt());
    }
}
