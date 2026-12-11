package com.asama.network.security;

import com.asama.network.domain.Agent;
import com.asama.network.repository.AgentRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Generates, hashes and verifies agent API keys.
 *
 * WHY plain SHA-256 and not bcrypt: the key is 256 bits of CSPRNG output, not a human password,
 * so it cannot be brute-forced or dictionary-attacked. A fast hash also lets us look the agent up
 * by hash with a single indexed query on every request (bcrypt would force a per-agent scan).
 */
@Service
public class ApiKeyService {

    private static final String PREFIX = "asama_";   // makes leaked keys easy to grep / secret-scan

    private final SecureRandom random = new SecureRandom();
    private final AgentRepository agentRepository;

    public ApiKeyService(AgentRepository agentRepository) {
        this.agentRepository = agentRepository;
    }

    public String generateRawKey() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hash(String rawKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);   // 64 hex chars, matches Agent.apiKeyHash length
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);   // every JVM must ship SHA-256
        }
    }

    public Optional<Agent> authenticate(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) return Optional.empty();
        return agentRepository.findByApiKeyHash(hash(rawKey.trim()));
    }
}
