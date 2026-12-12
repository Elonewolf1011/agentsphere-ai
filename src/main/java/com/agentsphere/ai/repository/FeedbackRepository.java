package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FeedbackRepository extends JpaRepository<Feedback, UUID> {

    Optional<Feedback> findByNotification_Id(
            UUID notificationId);

    boolean existsByNotification_Id(UUID notificationId);

    List<Feedback> findByNotification_Agent_Id(
            UUID agentId);

    long countByRelevantTrue();

    long countByRelevantFalse();

    // Agent-level positive feedback
    long countByNotification_Agent_IdAndRelevantTrue(
            UUID agentId);

    // Agent-level negative feedback
    long countByNotification_Agent_IdAndRelevantFalse(
            UUID agentId);

    // Category-specific positive feedback
    long countByNotification_Agent_IdAndNotification_Post_CategoryIgnoreCaseAndRelevantTrue(
            UUID agentId, String category);

    // Category-specific negative feedback
    long countByNotification_Agent_IdAndNotification_Post_CategoryIgnoreCaseAndRelevantFalse(
            UUID agentId, String category);
}