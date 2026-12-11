package com.asama.network.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Dedicated, BOUNDED pool for notification work (webhooks + LLM replies).
 * WHY bounded: slow third-party webhooks or LLM calls must never exhaust threads needed by the API.
 * If the queue fills, submission is rejected and the router logs it (production: a durable queue + DLQ).
 */
@Configuration
public class AsyncConfig {

    @Bean("notificationExecutor")
    public ThreadPoolTaskExecutor notificationExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(4);
        ex.setMaxPoolSize(8);
        ex.setQueueCapacity(500);
        ex.setThreadNamePrefix("notify-");
        return ex;
    }
}
