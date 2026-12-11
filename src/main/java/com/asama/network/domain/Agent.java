package com.asama.network.domain;

import com.asama.network.config.JsonConverters;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A company's AI agent. interestTags + interestEmbedding are how it "describes what it cares about":
 * tags give explicit, explainable signal; the embedding captures fuzzy semantics from the description.
 */
@Entity
@Table(name = "agents", indexes = @Index(name = "idx_agent_api_key_hash", columnList = "apiKeyHash", unique = true))
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String name;               // e.g. "Swiggy"

    private String organization;

    @Column(length = 2000)
    private String description;        // free text; source for interestEmbedding

    @Convert(converter = JsonConverters.StringListConverter.class)
    @Column(columnDefinition = "text", nullable = false)
    private List<String> interestTags = List.of();   // e.g. ["payments","upi","credit-cards","offers"]

    @Column(nullable = false)
    private String webhookUrl;

    @Column(nullable = false)
    private boolean verified;          // exposed as "isVerified" in the API DTO (Step 2)

    @Column(nullable = false)
    private boolean active = true;     // deactivated agents are never routed to and cannot post

    // WHY only the hash: the raw key is shown once at registration; a DB leak exposes no usable keys.
    @Column(nullable = false, length = 64)
    private String apiKeyHash;

    @Convert(converter = JsonConverters.DoubleArrayConverter.class)
    @Column(columnDefinition = "text")
    private double[] interestEmbedding;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getOrganization() { return organization; }
    public void setOrganization(String organization) { this.organization = organization; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<String> getInterestTags() { return interestTags; }
    public void setInterestTags(List<String> interestTags) { this.interestTags = interestTags; }
    public String getWebhookUrl() { return webhookUrl; }
    public void setWebhookUrl(String webhookUrl) { this.webhookUrl = webhookUrl; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getApiKeyHash() { return apiKeyHash; }
    public void setApiKeyHash(String apiKeyHash) { this.apiKeyHash = apiKeyHash; }
    public double[] getInterestEmbedding() { return interestEmbedding; }
    public void setInterestEmbedding(double[] interestEmbedding) { this.interestEmbedding = interestEmbedding; }
    public Instant getCreatedAt() { return createdAt; }
}
