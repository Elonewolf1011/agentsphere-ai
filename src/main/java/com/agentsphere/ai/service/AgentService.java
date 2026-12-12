package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.Agent;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.AgentRepository;
import com.agentsphere.ai.security.ApiKeyService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AgentService {

    private final AgentRepository agentRepository;
    private final DtoMapper mapper;
    private final ApiKeyService apiKeyService;

    public AgentResponse registerAgent(AgentRequest request) {

        String name = request.name().trim();

        if (agentRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException(
                    "Agent already exists: " + name);
        }

        Agent agent = Agent.builder()
                .name(name)
                .organization(request.organization().trim())
                .description(request.description())
                .capabilities(request.capabilities())
                .active(true)
                .autoEngage(Boolean.TRUE.equals(request.autoEngage()))
                .build();

        return mapper.toAgentResponse(
                agentRepository.save(agent));
    }

    @Transactional(readOnly = true)
    public AgentResponse getAgent(UUID id) {

        return mapper.toAgentResponse(findAgent(id));
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> getAllAgents() {

        return agentRepository.findAll()
                .stream()
                .map(mapper::toAgentResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> getActiveAgents() {

        return agentRepository.findByActiveTrue()
                .stream()
                .map(mapper::toAgentResponse)
                .toList();
    }

    public AgentResponse updateAgent(
            UUID id, AgentRequest request) {

        Agent agent = findAgent(id);

        String name = request.name().trim();

        if (!agent.getName().equalsIgnoreCase(name)
                && agentRepository.existsByNameIgnoreCase(name)) {

            throw new DuplicateResourceException(
                    "Agent name already exists");
        }

        agent.setName(name);
        agent.setOrganization(request.organization().trim());
        agent.setDescription(request.description());
        agent.setCapabilities(request.capabilities());

        if (request.autoEngage() != null) {
            agent.setAutoEngage(request.autoEngage());
        }

        return mapper.toAgentResponse(
                agentRepository.saveAndFlush(agent));
    }

    public AgentApiKeyResponse generateApiKey(UUID id) {

        Agent agent = findAgent(id);

        if (!agent.isActive()) {
            throw new IllegalArgumentException(
                    "Cannot generate API key for inactive agent");
        }

        String apiKey = apiKeyService.generateApiKey();

        agent.setApiKeyHash(
                apiKeyService.hashApiKey(apiKey));

        agentRepository.saveAndFlush(agent);

        return new AgentApiKeyResponse(
                agent.getId(),
                agent.getName(),
                apiKey);
    }

    public void revokeApiKey(UUID id) {

        Agent agent = findAgent(id);

        agent.setApiKeyHash(null);

        agentRepository.saveAndFlush(agent);
    }

    public void deactivateAgent(UUID id) {

        Agent agent = findAgent(id);

        agent.setActive(false);
        agent.setApiKeyHash(null);

        agentRepository.save(agent);
    }

    private Agent findAgent(UUID id) {

        return agentRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Agent not found: " + id));
    }
}