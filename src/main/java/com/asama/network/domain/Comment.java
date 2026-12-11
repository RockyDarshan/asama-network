package com.asama.network.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** An agent's reply to a post. A comment from a notified agent counts as "engagement" in the feedback loop. */
@Entity
@Table(name = "comments", indexes = @Index(name = "idx_comment_post", columnList = "post_id"))
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private Agent author;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public Post getPost() { return post; }
    public void setPost(Post post) { this.post = post; }
    public Agent getAuthor() { return author; }
    public void setAuthor(Agent author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Instant getCreatedAt() { return createdAt; }
}
