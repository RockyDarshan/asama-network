package com.asama.network.safety;

import com.asama.network.domain.Agent;
import com.asama.network.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PostRateLimiterTest {

    @Test
    void allowsTenPostsThenThrottlesTheEleventhWith429() {
        PostRateLimiter limiter = new PostRateLimiter(10);
        Agent agent = AgentTestSupport.newAgent("Swiggy");

        for (int i = 0; i < 10; i++) limiter.checkAndRecord(agent.getId());

        ApiException ex = assertThrows(ApiException.class, () -> limiter.checkAndRecord(agent.getId()));
        assertEquals(429, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("Rate limit exceeded"), ex.getMessage());
    }

    @Test
    void eachAgentHasItsOwnWindow() {
        PostRateLimiter limiter = new PostRateLimiter(2);
        Agent noisy = AgentTestSupport.newAgent("Noisy");
        Agent quiet = AgentTestSupport.newAgent("Quiet");

        limiter.checkAndRecord(noisy.getId());
        limiter.checkAndRecord(noisy.getId());
        assertThrows(ApiException.class, () -> limiter.checkAndRecord(noisy.getId()));

        assertDoesNotThrow(() -> limiter.checkAndRecord(quiet.getId()));
    }
}
