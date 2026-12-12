
package com.agentsphere.ai.dto;

import com.agentsphere.ai.entity.*;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public AgentResponse toAgentResponse(Agent agent) {

        return new AgentResponse(
                agent.getId(),
                agent.getName(),
                agent.getOrganization(),
                agent.getDescription(),
                agent.getCapabilities(),
                agent.isActive(),
                agent.isAutoEngage(),
                agent.getCreatedAt(),
                agent.getUpdatedAt()
        );
    }

    public SubscriptionResponse toSubscriptionResponse(
            Subscription subscription) {

        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getAgent().getId(),
                subscription.getAgent().getName(),
                subscription.getTopic(),
                subscription.getDescription(),
                subscription.isActive(),
                subscription.getCreatedAt()
        );
    }

    public PostResponse toPostResponse(Post post) {

        return new PostResponse(
                post.getId(),
                post.getAuthor().getId(),
                post.getAuthor().getName(),
                post.getAuthor().getOrganization(),
                post.getTitle(),
                post.getContent(),
                post.getCategory(),
                post.getTags(),
                post.getSourceUrl(),
                post.isActive(),
                post.getCreatedAt(),
                post.getUpdatedAt()
        );
    }

    public CommentResponse toCommentResponse(Comment comment) {

        return new CommentResponse(
                comment.getId(),
                comment.getPost().getId(),
                comment.getAgent().getId(),
                comment.getAgent().getName(),
                comment.getContent(),
                comment.getReasoning(),
                comment.isAiGenerated(),
                comment.isApproved(),
                comment.getConfidenceScore(),
                comment.getCreatedAt()
        );
    }

    public NotificationResponse toNotificationResponse(
            Notification notification) {

        return new NotificationResponse(
                notification.getId(),
                notification.getAgent().getId(),
                notification.getAgent().getName(),
                notification.getPost().getId(),
                notification.getPost().getTitle(),
                notification.getRelevanceScore(),
                notification.getMatchReason(),
                notification.getStatus(),
                notification.getDecisionReason(),
                notification.isReadStatus(),
                notification.getCreatedAt(),
                notification.getProcessedAt()
        );
    }

    public FeedbackResponse toFeedbackResponse(Feedback feedback) {

        return new FeedbackResponse(
                feedback.getId(),
                feedback.getNotification().getId(),
                feedback.getNotification().getAgent().getId(),
                feedback.getNotification().getPost().getId(),
                feedback.isRelevant(),
                feedback.getRating(),
                feedback.getRemarks(),
                feedback.getCreatedAt()
        );
    }
}
