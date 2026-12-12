package com.agentsphere.ai.matching;

import com.agentsphere.ai.repository.FeedbackRepository;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdaptiveRelevanceService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    AdaptiveRelevanceService.class);

    private static final double MAX_ADJUSTMENT = 0.10;

    private static final double SMOOTHING_FACTOR = 2.0;

    private final FeedbackRepository feedbackRepository;

    @Transactional(readOnly = true)
    public double adjustScore(
            UUID agentId,
            String category,
            double originalScore) {

        if (agentId == null) {
            throw new IllegalArgumentException(
                    "Agent ID is required");
        }

        if (!Double.isFinite(originalScore)
                || originalScore < 0
                || originalScore > 1) {

            throw new IllegalArgumentException(
                    "Invalid original relevance score");
        }

        if (category == null || category.isBlank()) {
            return originalScore;
        }

        long positiveFeedback =
                feedbackRepository
                        .countByNotification_Agent_IdAndNotification_Post_CategoryIgnoreCaseAndRelevantTrue(
                                agentId, category.trim());

        long negativeFeedback =
                feedbackRepository
                        .countByNotification_Agent_IdAndNotification_Post_CategoryIgnoreCaseAndRelevantFalse(
                                agentId, category.trim());

        long totalFeedback =
                positiveFeedback + negativeFeedback;

        double adjustment = MAX_ADJUSTMENT
                * (positiveFeedback - negativeFeedback)
                / (totalFeedback + SMOOTHING_FACTOR);

        double finalScore = Math.max(
                0.0,
                Math.min(1.0, originalScore + adjustment)
        );

        log.info(
                "Adaptive relevance - Agent: {}, Category: {}, "
                + "Positive: {}, Negative: {}, Original: {}, "
                + "Adjustment: {}, Final: {}",
                agentId,
                category,
                positiveFeedback,
                negativeFeedback,
                originalScore,
                adjustment,
                finalScore
        );

        return finalScore;
    }
}