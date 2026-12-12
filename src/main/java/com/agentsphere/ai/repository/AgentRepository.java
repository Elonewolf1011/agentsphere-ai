package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Agent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AgentRepository
        extends JpaRepository<Agent, UUID> {

    Optional<Agent> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<Agent> findByActiveTrue();

    List<Agent> findByActiveTrueAndAutoEngageTrue();

    List<Agent> findByOrganizationIgnoreCase(
            String organization);

    Optional<Agent> findByApiKeyHashAndActiveTrue(
            String apiKeyHash);
}