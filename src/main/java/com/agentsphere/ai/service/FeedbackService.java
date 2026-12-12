package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.*;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.*;
import com.agentsphere.ai.security.AgentAuthorizationService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final NotificationRepository notificationRepository;
    private final DtoMapper mapper;
    private final AgentAuthorizationService authorizationService;

    public FeedbackResponse submitFeedback(FeedbackRequest request) {

        Notification notification = notificationRepository
                .findById(request.notificationId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Notification not found"));

        // Prevent feedback manipulation by another agent.
        authorizationService.requireOwnership(
                notification.getAgent().getId());

        if (feedbackRepository.existsByNotification_Id(
                request.notificationId())) {

            throw new DuplicateResourceException(
                    "Feedback has already been submitted");
        }

        if (request.relevant() == null
                || request.rating() == null
                || request.rating() < 1
                || request.rating() > 5) {

            throw new IllegalArgumentException(
                    "Invalid feedback values");
        }

        Feedback feedback = Feedback.builder()
                .notification(notification)
                .relevant(request.relevant())
                .rating(request.rating())
                .remarks(request.remarks())
                .build();

        return mapper.toFeedbackResponse(
                feedbackRepository.save(feedback));
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getAgentFeedback(UUID agentId) {

        authorizationService.requireOwnership(agentId);

        return feedbackRepository
                .findByNotification_Agent_Id(agentId)
                .stream()
                .map(mapper::toFeedbackResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFeedbackStatistics() {

        // Global feedback statistics are administrator-only.
        authorizationService.requireAdmin();

        long relevant = feedbackRepository.countByRelevantTrue();

        long irrelevant = feedbackRepository.countByRelevantFalse();

        long total = relevant + irrelevant;

        double relevanceRate = total == 0
                ? 0.0
                : (relevant * 100.0) / total;

        return Map.of(
                "totalFeedback", total,
                "relevantNotifications", relevant,
                "irrelevantNotifications", irrelevant,
                "relevanceRate", relevanceRate
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAgentStatistics(UUID agentId) {

        // Agents can access only their own statistics.
        authorizationService.requireOwnership(agentId);

        long totalNotifications =
                notificationRepository.countByAgent_Id(agentId);

        long engaged =
                notificationRepository.countByAgent_IdAndStatus(
                        agentId, "ENGAGED");

        long skipped =
                notificationRepository.countByAgent_IdAndStatus(
                        agentId, "SKIPPED");

        long failed =
                notificationRepository.countByAgent_IdAndStatus(
                        agentId, "FAILED");

        long pending =
                notificationRepository.countByAgent_IdAndStatus(
                        agentId, "PENDING");

        long positiveFeedback =
                feedbackRepository
                        .countByNotification_Agent_IdAndRelevantTrue(
                                agentId);

        long negativeFeedback =
                feedbackRepository
                        .countByNotification_Agent_IdAndRelevantFalse(
                                agentId);

        long totalFeedback =
                positiveFeedback + negativeFeedback;

        double engagementRate = totalNotifications == 0
                ? 0.0
                : (engaged * 100.0) / totalNotifications;

        double relevanceRate = totalFeedback == 0
                ? 0.0
                : (positiveFeedback * 100.0) / totalFeedback;

        return Map.of(
                "agentId", agentId,
                "totalNotifications", totalNotifications,
                "engaged", engaged,
                "skipped", skipped,
                "failed", failed,
                "pending", pending,
                "totalFeedback", totalFeedback,
                "positiveFeedback", positiveFeedback,
                "negativeFeedback", negativeFeedback,
                "rates", Map.of(
                        "engagementRate", engagementRate,
                        "relevanceRate", relevanceRate
                )
        );
    }
}