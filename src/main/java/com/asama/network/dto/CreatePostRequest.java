package com.asama.network.dto;

/** No bean-validation here on purpose: ContentModerationService owns all content rules in one place. */
public record CreatePostRequest(String content) {}
