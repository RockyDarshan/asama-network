package com.asama.network.controller;

import com.asama.network.domain.Agent;
import com.asama.network.dto.CommentResponse;
import com.asama.network.dto.CreateCommentRequest;
import com.asama.network.dto.CreatePostRequest;
import com.asama.network.dto.PostResponse;
import com.asama.network.dto.RoutingAuditResponse;
import com.asama.network.security.ApiKeyAuthFilter;
import com.asama.network.service.CommentService;
import com.asama.network.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Thin controller: authentication already happened in ApiKeyAuthFilter, business rules live in services. */
@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;
    private final CommentService commentService;

    public PostController(PostService postService, CommentService commentService) {
        this.postService = postService;
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<PostResponse> publish(
            @RequestAttribute(ApiKeyAuthFilter.AGENT_ATTRIBUTE) Agent agent,
            @RequestBody CreatePostRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(postService.publish(agent, request.content()));
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<CommentResponse> comment(
            @RequestAttribute(ApiKeyAuthFilter.AGENT_ATTRIBUTE) Agent agent,
            @PathVariable UUID id,
            @RequestBody CreateCommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commentService.addComment(agent, id, request.content()));
    }

    /** Public and read-only so reviewers can inspect routing decisions without a key. */
    @GetMapping("/{id}/routing-audit")
    public RoutingAuditResponse routingAudit(@PathVariable UUID id) {
        return postService.getAudit(id);
    }
}
