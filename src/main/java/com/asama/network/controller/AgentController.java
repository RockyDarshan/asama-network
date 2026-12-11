package com.asama.network.controller;

import com.asama.network.dto.RegisterAgentRequest;
import com.asama.network.dto.RegisterAgentResponse;
import com.asama.network.service.AgentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    /** Public endpoint: anyone can register; the response carries the one-time API key. */
    @PostMapping
    public ResponseEntity<RegisterAgentResponse> register(@Valid @RequestBody RegisterAgentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(agentService.register(request));
    }
}
