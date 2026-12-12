package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.*;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.*;
import com.agentsphere.ai.security.AgentAuthorizationService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AgentRepository agentRepository;
    private final PostRepository postRepository;
    private final DtoMapper mapper;
    private final AgentAuthorizationService authorizationService;

    public NotificationResponse createNotification(
            NotificationRequest request) {

        Agent agent = agentRepository.findById(request.agentId())
                .filter(Agent::isActive)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Active agent not found"));

        Post post = postRepository.findById(request.postId())
                .filter(Post::isActive)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Post not found"));

        if (post.getAuthor().getId().equals(agent.getId())) {
            throw new IllegalArgumentException(
                    "Cannot notify the post author");
        }

        Double score = request.relevanceScore();

        if (score == null || !Double.isFinite(score)
                || score < 0 || score > 1) {
            throw new IllegalArgumentException(
                    "Invalid relevance score");
        }

        // Reuse existing notification during event retries.
        var existing = notificationRepository
                .findByAgent_IdAndPost_Id(
                        agent.getId(), post.getId());

        if (existing.isPresent()) {
            return mapper.toNotificationResponse(existing.get());
        }

        Notification notification = Notification.builder()
                .agent(agent)
                .post(post)
                .relevanceScore(score)
                .matchReason(request.matchReason())
                .status("PENDING")
                .readStatus(false)
                .build();

        return mapper.toNotificationResponse(
                notificationRepository.saveAndFlush(notification));
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> getAgentNotifications(
            UUID agentId, int page, int size) {

        authorizationService.requireOwnership(agentId);

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Invalid pagination parameters");
        }

        return notificationRepository
                .findByAgent_IdOrderByCreatedAtDesc(
                        agentId, PageRequest.of(page, size))
                .map(mapper::toNotificationResponse);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getPostNotifications(
            UUID postId) {

        authorizationService.requireAdmin();

        return notificationRepository.findByPost_Id(postId)
                .stream()
                .map(mapper::toNotificationResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(UUID agentId) {

        authorizationService.requireOwnership(agentId);

        return notificationRepository
                .countByAgent_IdAndReadStatusFalse(agentId);
    }

    public NotificationResponse markAsRead(UUID notificationId) {

        Notification notification =
                findNotification(notificationId);

        authorizationService.requireOwnership(
                notification.getAgent().getId());

        notification.setReadStatus(true);

        return mapper.toNotificationResponse(
                notificationRepository.save(notification));
    }

    // Internal operation only.
    public NotificationResponse updateDecision(
            UUID notificationId,
            String status,
            String reason) {

        Set<String> allowedStatuses = Set.of(
                "ENGAGED", "SKIPPED", "FAILED");

        if (status == null || !allowedStatuses.contains(status)) {
            throw new IllegalArgumentException(
                    "Invalid notification status");
        }

        Notification notification =
                findNotification(notificationId);

        // Repeated identical decisions are safe.
        if (status.equals(notification.getStatus())) {
            return mapper.toNotificationResponse(notification);
        }

        if (!"PENDING".equals(notification.getStatus())) {
            throw new IllegalArgumentException(
                    "Notification has already been processed");
        }

        notification.setStatus(status);
        notification.setDecisionReason(reason);
        notification.setProcessedAt(Instant.now());

        return mapper.toNotificationResponse(
                notificationRepository.saveAndFlush(notification));
    }

    private Notification findNotification(UUID id) {

        return notificationRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Notification not found"));
    }
}