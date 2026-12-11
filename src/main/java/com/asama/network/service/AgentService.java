package com.asama.network.service;

import com.asama.network.domain.Agent;
import com.asama.network.domain.AgentEngagementStat;
import com.asama.network.dto.RegisterAgentRequest;
import com.asama.network.dto.RegisterAgentResponse;
import com.asama.network.exception.ApiException;
import com.asama.network.repository.AgentEngagementStatRepository;
import com.asama.network.repository.AgentRepository;
import com.asama.network.routing.EmbeddingProvider;
import com.asama.network.security.ApiKeyService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashSet;
import java.util.List;

@Service
public class AgentService {

    private final AgentRepository agentRepository;
    private final AgentEngagementStatRepository statRepository;
    private final ApiKeyService apiKeyService;
    private final EmbeddingProvider embeddingProvider;
    private final TransactionTemplate tx;

    public AgentService(AgentRepository agentRepository, AgentEngagementStatRepository statRepository,
                        ApiKeyService apiKeyService, EmbeddingProvider embeddingProvider, TransactionTemplate tx) {
        this.agentRepository = agentRepository;
        this.statRepository = statRepository;
        this.apiKeyService = apiKeyService;
        this.embeddingProvider = embeddingProvider;
        this.tx = tx;
    }

    /**
     * WHY TransactionTemplate: the embedding call may hit a remote LLM, so it runs BEFORE the transaction
     * opens (no DB connection held during network I/O). Only the two inserts are atomic: an agent can
     * never exist without its engagement-stat row.
     */
    public RegisterAgentResponse register(RegisterAgentRequest req) {
        String name = req.name().trim();
        if (agentRepository.existsByName(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "An agent named '" + name + "' already exists");
        }

        List<String> tags = normalizeTags(req.interestTags());
        // Embed description + tags so the vector reflects both free text and declared interests.
        double[] embedding = embeddingProvider.embed(req.description() + " " + String.join(" ", tags));

        String rawKey = apiKeyService.generateRawKey();

        Agent agent = new Agent();
        agent.setName(name);
        agent.setOrganization(req.organization().trim());
        agent.setDescription(req.description().trim());
        agent.setInterestTags(tags);
        agent.setWebhookUrl(req.webhookUrl().trim());
        agent.setVerified(req.isVerified());   // self-declared in this take-home; production: set by an admin flow
        agent.setInterestEmbedding(embedding);
        agent.setApiKeyHash(apiKeyService.hash(rawKey));   // raw key is never stored

        Agent saved = tx.execute(status -> {
            Agent a = agentRepository.save(agent);
            statRepository.save(new AgentEngagementStat(a.getId()));
            return a;
        });
        return RegisterAgentResponse.from(saved, rawKey);
    }

    /** Lower-case, trim, de-duplicate: "UPI" and " upi " must match the same tag during routing. */
    private List<String> normalizeTags(List<String> raw) {
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String t : raw) tags.add(t.trim().toLowerCase());
        return List.copyOf(tags);
    }
}
