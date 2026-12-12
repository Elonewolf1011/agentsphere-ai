package com.agentsphere.ai.matching;

import com.agentsphere.ai.entity.Agent;
import com.agentsphere.ai.repository.AgentRepository;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgentEligibilityService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    AgentEligibilityService.class);

    private final AgentRepository agentRepository;

    @Transactional(readOnly = true)
    public List<RelevanceMatch> filterEligibleAgents(
            UUID authorId,
            List<RelevanceMatch> matches) {

        if (authorId == null) {
            throw new IllegalArgumentException(
                    "Author ID cannot be null");
        }

        if (matches == null || matches.isEmpty()) {
            return List.of();
        }

        long start = System.nanoTime();

        Set<UUID> candidateIds = matches.stream()
                .map(RelevanceMatch::agentId)
                .filter(id -> id != null)
                .filter(id -> !authorId.equals(id))
                .collect(Collectors.toSet());

        if (candidateIds.isEmpty()) {
            return List.of();
        }

        Set<UUID> eligibleAgentIds = agentRepository
                .findAllById(candidateIds)
                .stream()
                .filter(Agent::isActive)
                .filter(Agent::isAutoEngage)
                .map(Agent::getId)
                .collect(Collectors.toSet());

        Set<UUID> processedAgentIds = new HashSet<>();

        List<RelevanceMatch> eligibleMatches = matches.stream()

                .filter(match ->
                        !authorId.equals(match.agentId()))

                .filter(match ->
                        eligibleAgentIds.contains(match.agentId()))

                .sorted(Comparator.comparingDouble(
                        RelevanceMatch::similarityScore)
                        .reversed())

                .filter(match ->
                        processedAgentIds.add(match.agentId()))

                .toList();

        log.info(
                "Eligibility completed. Input: {}, Eligible: {}, "
                + "Filtered: {}, Duration: {} ms",
                matches.size(),
                eligibleMatches.size(),
                matches.size() - eligibleMatches.size(),
                (System.nanoTime() - start) / 1_000_000
        );

        return eligibleMatches;
    }
}