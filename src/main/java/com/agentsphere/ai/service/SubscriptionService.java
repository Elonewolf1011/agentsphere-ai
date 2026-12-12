package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.*;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.*;
import com.agentsphere.ai.embedding.EmbeddingService;
import com.agentsphere.ai.embedding.VectorRepository;
import com.agentsphere.ai.security.AgentAuthorizationService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final AgentRepository agentRepository;
    private final DtoMapper mapper;
    private final EmbeddingService embeddingService;
    private final VectorRepository vectorRepository;
    private final AgentAuthorizationService authorizationService;

    public SubscriptionResponse subscribe(
            SubscriptionRequest request) {

        // Agents can subscribe only using their own identity.
        authorizationService.requireOwnership(
                request.agentId());

        Agent agent = agentRepository.findById(request.agentId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Agent not found"));

        if (!agent.isActive()) {

            throw new IllegalArgumentException(
                    "Agent is inactive");
        }

        String topic = request.topic().trim();

        if (subscriptionRepository
                .existsByAgent_IdAndTopicIgnoreCase(
                        agent.getId(), topic)) {

            throw new DuplicateResourceException(
                    "Agent already subscribed to this topic");
        }

        Subscription subscription = Subscription.builder()
                .agent(agent)
                .topic(topic)
                .description(request.description())
                .active(true)
                .build();

        // Generate embedding using Ollama.
        String embeddingText = buildEmbeddingText(
                topic,
                request.description()
        );

        float[] embedding =
                embeddingService.generateEmbedding(embeddingText);

        Subscription savedSubscription =
                subscriptionRepository.saveAndFlush(subscription);

        // Store generated vector in PostgreSQL.
        vectorRepository.saveEmbedding(
                savedSubscription.getId(),
                embedding
        );

        return mapper.toSubscriptionResponse(savedSubscription);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> getAgentSubscriptions(
            UUID agentId) {

        authorizationService.requireOwnership(agentId);

        if (!agentRepository.existsById(agentId)) {

            throw new ResourceNotFoundException(
                    "Agent not found");
        }

        return subscriptionRepository
                .findByAgent_IdAndActiveTrue(agentId)
                .stream()
                .map(mapper::toSubscriptionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> getAllSubscriptions() {

        // Only administrators can view every subscription.
        authorizationService.requireAdmin();

        return subscriptionRepository.findByActiveTrue()
                .stream()
                .map(mapper::toSubscriptionResponse)
                .toList();
    }

    public void unsubscribe(UUID subscriptionId) {

        Subscription subscription = subscriptionRepository
                .findById(subscriptionId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Subscription not found"));

        authorizationService.requireOwnership(
                subscription.getAgent().getId());

        subscription.setActive(false);

        subscriptionRepository.save(subscription);

        // Remove embedding for inactive subscription.
        vectorRepository.deleteEmbedding(subscriptionId);
    }

    private String buildEmbeddingText(
            String topic,
            String description) {

        StringBuilder text = new StringBuilder();

        text.append("Topic: ").append(topic);

        if (description != null && !description.isBlank()) {

            text.append("\nDescription: ")
                    .append(description.trim());
        }

        return text.toString();
    }
}