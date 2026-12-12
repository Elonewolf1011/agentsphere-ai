package com.agentsphere.ai.repository;

import com.agentsphere.ai.entity.Notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    Page<Notification> findByAgent_IdOrderByCreatedAtDesc(
            UUID agentId, Pageable pageable);

    List<Notification> findByAgent_IdAndReadStatusFalse(
            UUID agentId);

    List<Notification> findByPost_Id(UUID postId);

    Page<Notification> findByStatusOrderByCreatedAtAsc(
            String status, Pageable pageable);

    boolean existsByAgent_IdAndPost_Id(
            UUID agentId, UUID postId);

    Optional<Notification> findByAgent_IdAndPost_Id(
            UUID agentId, UUID postId);

    long countByAgent_IdAndReadStatusFalse(
            UUID agentId);

    long countByAgent_Id(UUID agentId);

    long countByAgent_IdAndStatus(
            UUID agentId, String status);
}