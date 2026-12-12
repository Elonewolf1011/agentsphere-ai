
package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    List<Subscription> findByAgent_Id(UUID agentId);

    List<Subscription> findByAgent_IdAndActiveTrue(UUID agentId);

    List<Subscription> findByActiveTrue();

    boolean existsByAgent_IdAndTopicIgnoreCase(
            UUID agentId, String topic);

    List<Subscription> findByTopicIgnoreCaseAndActiveTrue(
            String topic);
}
