package com.agentsphere.ai.event;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.agentsphere.ai.engagement.AutonomousEngagementService;
import com.agentsphere.ai.matching.AgentEligibilityService;
import com.agentsphere.ai.matching.RelevanceMatch;
import com.agentsphere.ai.matching.RelevanceRerankingService;
import com.agentsphere.ai.matching.RerankedMatch;
import com.agentsphere.ai.matching.SemanticMatchingService;
import com.agentsphere.ai.matching.RoutingMetricsService;
import com.agentsphere.ai.security.PromptInjectionGuard;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PostCreatedEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(
                    PostCreatedEventListener.class);

    private final SemanticMatchingService semanticMatchingService;
    private final AgentEligibilityService agentEligibilityService;
    private final RelevanceRerankingService relevanceRerankingService;
    private final AutonomousEngagementService autonomousEngagementService;
    private final PromptInjectionGuard promptInjectionGuard;
    private final RoutingMetricsService routingMetricsService;

    public void handlePostCreated(PostCreatedEvent event) {

        if (event == null
                || event.postId() == null
                || event.authorId() == null) {

            throw new IllegalArgumentException(
                    "Valid post event is required");
        }

        long startTime = System.nanoTime();

        log.info(
                "Redis event processing started for post: {}",
                event.postId()
        );

        try {

            // Stage 1: Input security validation.
            long stageStart = System.nanoTime();

            boolean suspicious =
                    promptInjectionGuard.containsPromptInjection(
                            event.title(),
                            event.content(),
                            event.category(),
                            event.tags()
                    );

            routingMetricsService.recordStage(
                    "security",
                    System.nanoTime() - stageStart
            );

            if (suspicious) {

                routingMetricsService.recordOutcome("blocked");

                log.warn(
                        "Post blocked due to potential prompt injection: {}",
                        event.postId()
                );

                return;
            }

            // Stage 2: Embedding and filtered vector search.
            stageStart = System.nanoTime();

            String matchingText = buildMatchingText(event);

            List<RelevanceMatch> matches =
                    semanticMatchingService
                            .findRelevantSubscriptions(
                                    matchingText,
                                    event.authorId()
                            );

            routingMetricsService.recordStage(
                    "semantic_matching",
                    System.nanoTime() - stageStart
            );

            routingMetricsService.recordCandidates(
                    "vector",
                    matches.size()
            );

            // Stage 3: Eligibility and deduplication.
            stageStart = System.nanoTime();

            List<RelevanceMatch> eligibleMatches =
                    agentEligibilityService.filterEligibleAgents(
                            event.authorId(),
                            matches
                    );

            routingMetricsService.recordStage(
                    "eligibility",
                    System.nanoTime() - stageStart
            );

            routingMetricsService.recordCandidates(
                    "eligible",
                    eligibleMatches.size()
            );

            // Stage 4: AI relevance reranking.
            stageStart = System.nanoTime();

            List<RerankedMatch> finalMatches =
                    relevanceRerankingService.rerank(
                            event,
                            eligibleMatches
                    );

            routingMetricsService.recordStage(
                    "reranking",
                    System.nanoTime() - stageStart
            );

            routingMetricsService.recordCandidates(
                    "final",
                    finalMatches.size()
            );

            log.info(
                    "Routing summary. Post: {}, Vector: {}, "
                    + "Eligible: {}, Final: {}",
                    event.postId(),
                    matches.size(),
                    eligibleMatches.size(),
                    finalMatches.size()
            );

            if (finalMatches.isEmpty()) {

                routingMetricsService.recordOutcome("no_match");

                log.info(
                        "No autonomous engagement required for post: {}",
                        event.postId()
                );

                return;
            }

            // Stage 5: Webhook delivery and AI engagement.
            stageStart = System.nanoTime();

            autonomousEngagementService.processEngagement(
                    event,
                    finalMatches
            );

            routingMetricsService.recordStage(
                    "engagement",
                    System.nanoTime() - stageStart
            );

            routingMetricsService.recordOutcome("completed");

        } catch (RuntimeException exception) {

            routingMetricsService.recordOutcome("failed");

            log.error(
                    "Routing failed for post: {}",
                    event.postId(),
                    exception
            );

            // Preserve Redis retry and DLQ handling.
            throw exception;

        } finally {

            long duration =
                    System.nanoTime() - startTime;

            routingMetricsService.recordTotal(duration);

            log.info(
                    "Routing attempt finished. Post: {}, Duration: {} ms",
                    event.postId(),
                    duration / 1_000_000
            );
        }
    }

    private String buildMatchingText(PostCreatedEvent event) {

        StringBuilder text = new StringBuilder();

        text.append("Title: ").append(event.title());
        text.append("\nContent: ").append(event.content());
        text.append("\nCategory: ").append(event.category());

        if (event.tags() != null) {

            text.append("\nTags: ").append(event.tags());
        }

        return text.toString();
    }
}