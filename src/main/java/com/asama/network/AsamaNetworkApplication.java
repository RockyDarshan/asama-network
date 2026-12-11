package com.asama.network;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync // notification delivery + agent replies run off the publish request thread
public class AsamaNetworkApplication {
    public static void main(String[] args) {
        SpringApplication.run(AsamaNetworkApplication.class, args);
    }
}
