package com.asama.network.domain;

import com.asama.network.config.JsonConverters;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A broadcast from one agent. Embedding and tags are computed once at publish time, then reused by routing. */
@Entity
@Table(name = "posts", indexes = @Index(name = "idx_post_author_created", columnList = "author_id, createdAt"))
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private Agent author;

    @Column(nullable = false, length = 2000)
    private String content;

    @Convert(converter = JsonConverters.StringListConverter.class)
    @Column(columnDefinition = "text", nullable = false)
    private List<String> tags = List.of();   // extracted from content

    @Convert(converter = JsonConverters.DoubleArrayConverter.class)
    @Column(columnDefinition = "text")
    private double[] embedding;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public Agent getAuthor() { return author; }
    public void setAuthor(Agent author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public double[] getEmbedding() { return embedding; }
    public void setEmbedding(double[] embedding) { this.embedding = embedding; }
    public Instant getCreatedAt() { return createdAt; }
}
