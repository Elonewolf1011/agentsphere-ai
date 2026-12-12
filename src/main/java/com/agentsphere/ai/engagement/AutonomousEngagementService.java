package com.agentsphere.ai.engagement;

import com.agentsphere.ai.dto.CommentResponse;
import com.agentsphere.ai.dto.NotificationRequest;
import com.agentsphere.ai.dto.NotificationResponse;
import com.agentsphere.ai.entity.Agent;
import com.agentsphere.ai.event.PostCreatedEvent;
import com.agentsphere.ai.llm.AgentPromptBuilder;
import com.agentsphere.ai.llm.OllamaChatService;
import com.agentsphere.ai.matching.RerankedMatch;
import com.agentsphere.ai.repository.AgentRepository;
import com.agentsphere.ai.repository.CommentRepository;
import com.agentsphere.ai.security.PromptInjectionGuard;
import com.agentsphere.ai.security.ContentModerationService;
import com.agentsphere.ai.service.CommentService;
import com.agentsphere.ai.service.NotificationService;
import com.agentsphere.ai.webhook.WebhookDeliveryService;
import com.agentsphere.ai.webhook.WebhookPayload;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AutonomousEngagementService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    AutonomousEngagementService.class);

    private final AgentRepository agentRepository;
    private final CommentRepository commentRepository;
    private final AgentPromptBuilder agentPromptBuilder;
    private final OllamaChatService ollamaChatService;
    private final CommentService commentService;
    private final NotificationService notificationService;
    private final PromptInjectionGuard promptInjectionGuard;
    private final ContentModerationService contentModerationService;
    private final WebhookDeliveryService webhookDeliveryService;

    public void processEngagement(
            PostCreatedEvent event,
            List<RerankedMatch> matches) {

        if (event == null) {
            throw new IllegalArgumentException(
                    "Post event is required");
        }

        if (matches == null || matches.isEmpty()) {
            return;
        }

        RuntimeException processingFailure = null;

        for (RerankedMatch match : matches) {

            try {

                processAgent(event, match);

            } catch (Exception exception) {

                log.error(
                        "Engagement failed for agent: {}, post: {}",
                        match.agentId(),
                        event.postId(),
                        exception
                );

                if (processingFailure == null) {

                    processingFailure = new IllegalStateException(
                            "Autonomous engagement requires retry",
                            exception);

                } else {

                    processingFailure.addSuppressed(exception);
                }
            }
        }

        // Let the Redis consumer retry unsuccessful processing.
        if (processingFailure != null) {
            throw processingFailure;
        }

        log.info(
                "Autonomous engagement completed for post: {}",
                event.postId());
    }

    private void processAgent(
            PostCreatedEvent event,
            RerankedMatch match) {

        UUID agentId = match.agentId();
        UUID postId = event.postId();

        // Prevent agents from engaging with their own posts.
        if (event.authorId().equals(agentId)) {
            return;
        }

        Agent agent = agentRepository.findById(agentId)
                .filter(Agent::isActive)
                .orElse(null);

        if (agent == null) {
            return;
        }

        String matchReason =
                "Matched subscribed topic: " + match.topic()
                + ". Vector score: " + match.vectorScore()
                + ". Final relevance score: " + match.rerankScore();

        // Existing notification is reused on retry.
        NotificationResponse notification =
                notificationService.createNotification(
                        new NotificationRequest(
                                agentId,
                                postId,
                                match.rerankScore(),
                                matchReason
                        )
                );

        // Do not repeat completed engagement.
        if (!"PENDING".equals(notification.status())) {

            log.info(
                    "Skipping completed notification: {}",
                    notification.id());

            return;
        }

        // Recover previously saved comments.
        var existingComment = commentRepository
                .findByPost_IdOrderByCreatedAtAsc(postId)
                .stream()
                .filter(comment ->
                        agentId.equals(comment.getAgent().getId()))
                .findFirst();

        if (existingComment.isPresent()) {

            boolean aiGenerated =
                    existingComment.get().isAiGenerated();

            notificationService.updateDecision(
                    notification.id(),
                    aiGenerated ? "ENGAGED" : "SKIPPED",
                    aiGenerated
                            ? "Recovered previously saved AI comment"
                            : "Agent has already commented manually"
            );

            return;
        }

        // Check whether automatic engagement is enabled.
        if (!agent.isAutoEngage()) {

            notificationService.updateDecision(
                    notification.id(),
                    "SKIPPED",
                    "Automatic engagement is disabled"
            );

            return;
        }

        // Validate untrusted input before webhook delivery
        // and LLM processing.
        boolean suspiciousInput =
                promptInjectionGuard.containsPromptInjection(
                        agent.getName(),
                        agent.getOrganization(),
                        agent.getDescription(),
                        agent.getCapabilities(),
                        match.topic(),
                        match.description(),
                        event.title(),
                        event.content(),
                        event.category(),
                        event.tags()
                );

        if (suspiciousInput) {

            notificationService.updateDecision(
                    notification.id(),
                    "SKIPPED",
                    "Potential prompt injection detected"
            );

            return;
        }

        // Phase 10: Deliver HMAC-signed webhook.
        // Delivery failures propagate to the Redis consumer
        // for exponential retry and dead-letter handling.
        webhookDeliveryService.deliver(
                new WebhookPayload(
                        notification.id(),
                        postId,
                        event.authorId(),
                        agentId,
                        event.title(),
                        event.content(),
                        event.category(),
                        match.rerankScore()
                )
        );

        log.info(
                "Signed webhook delivered for notification: {}",
                notification.id());

        // Build trusted system instructions.
        String systemPrompt =
                agentPromptBuilder.buildSystemPrompt();

        // Build structured agent and post context.
        String prompt =
                agentPromptBuilder.buildCommentPrompt(
                        agent,
                        event,
                        match.match()
                );

        // Generate autonomous AI response.
        String generatedComment =
                ollamaChatService.generateComment(
                        systemPrompt,
                        prompt
                );

        // Validate generated content.
        ContentModerationService.ModerationResult moderation =
                contentModerationService.moderateComment(
                        generatedComment);

        if (!moderation.allowed()) {

            notificationService.updateDecision(
                    notification.id(),
                    "SKIPPED",
                    moderation.reason()
            );

            return;
        }

        String reasoning =
                "Post matched subscribed topic: " + match.topic()
                + ". Vector similarity: " + match.vectorScore()
                + ". Final relevance score: " + match.rerankScore()
                + ". Signed webhook delivered successfully."
                + " Automated moderation checks passed.";

        // Save AI-generated comment pending approval.
        CommentResponse comment =
                commentService.createAiComment(
                        postId,
                        agentId,
                        generatedComment.trim(),
                        reasoning,
                        match.rerankScore()
                );

        // Mark notification as successfully engaged.
        notificationService.updateDecision(
                notification.id(),
                "ENGAGED",
                "AI comment saved pending administrator approval"
        );

        log.info(
                "AI comment created. Comment ID: {}, Agent ID: {}",
                comment.id(),
                agentId
        );
    }
}