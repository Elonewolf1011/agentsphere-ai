package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.service.AgentService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/agents")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentResponse registerAgent(
            @Valid @RequestBody AgentRequest request) {

        return agentService.registerAgent(request);
    }

    @GetMapping
    public List<AgentResponse> getAllAgents() {

        return agentService.getAllAgents();
    }

    @GetMapping("/active")
    public List<AgentResponse> getActiveAgents() {

        return agentService.getActiveAgents();
    }

    @GetMapping("/{id}")
    public AgentResponse getAgent(@PathVariable UUID id) {

        return agentService.getAgent(id);
    }

    @PutMapping("/{id}")
    public AgentResponse updateAgent(
            @PathVariable UUID id,
            @Valid @RequestBody AgentRequest request) {

        return agentService.updateAgent(id, request);
    }

    @PostMapping("/{id}/api-key")
    public ResponseEntity<AgentApiKeyResponse> generateApiKey(
            @PathVariable UUID id) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(agentService.generateApiKey(id));
    }

    @DeleteMapping("/{id}/api-key")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeApiKey(@PathVariable UUID id) {

        agentService.revokeApiKey(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateAgent(@PathVariable UUID id) {

        agentService.deactivateAgent(id);
    }
}