package com.asama.network.repository;

import com.asama.network.domain.Agent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgentRepository extends JpaRepository<Agent, UUID> {

    /** Auth lookup: unique index on apiKeyHash makes this O(log n). */
    Optional<Agent> findByApiKeyHash(String apiKeyHash);

    boolean existsByName(String name);

    /** Used by the demo to reuse already-seeded agents (idempotent seeding). */
    Optional<Agent> findByName(String name);

    /** Used by the router: every active agent except the post's author. */
    List<Agent> findByActiveTrueAndIdNot(UUID authorId);
}
