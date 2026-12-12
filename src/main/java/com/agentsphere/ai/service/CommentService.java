package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.*;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.*;

import com.agentsphere.ai.security.AgentAuthorizationService;
import com.agentsphere.ai.security.ContentModerationService;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class CommentService {

    private static final Logger log =
            LoggerFactory.getLogger(CommentService.class);

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final AgentRepository agentRepository;
    private final DtoMapper mapper;

    private final AgentAuthorizationService authorizationService;
    private final ContentModerationService contentModerationService;

    public CommentResponse createComment(CommentRequest request) {

        // Prevent agents from commenting as another agent.

        authorizationService.requireOwnership(
                request.agentId());

        // SECURITY CHECK 1:
        // Moderate manually submitted comments.

        validateContent(request.content());

        Post post = findPost(request.postId());

        Agent agent = findAgent(request.agentId());

        validateComment(post, agent);

        Comment comment = Comment.builder()
                .post(post)
                .agent(agent)
                .content(request.content().trim())
                .aiGenerated(false)
                .approved(false)
                .build();

        return mapper.toCommentResponse(
                commentRepository.save(comment));
    }

    // Internal operation used by autonomous engagement.
    // Must not be directly exposed through a public controller.

    public CommentResponse createAiComment(
            UUID postId,
            UUID agentId,
            String content,
            String reasoning,
            Double confidenceScore) {

        Post post = findPost(postId);

        Agent agent = findAgent(agentId);

        validateComment(post, agent);

        if (!agent.isAutoEngage()) {

            throw new IllegalArgumentException(
                    "Automatic engagement is disabled");
        }

        // SECURITY CHECK 2:
        // Enforce moderation at the persistence boundary.

        validateContent(content);

        if (confidenceScore == null
                || !Double.isFinite(confidenceScore)
                || confidenceScore < 0
                || confidenceScore > 1) {

            throw new IllegalArgumentException(
                    "Confidence score must be between 0 and 1");
        }

        Comment comment = Comment.builder()
                .post(post)
                .agent(agent)
                .content(content.trim())
                .reasoning(reasoning)
                .confidenceScore(confidenceScore)
                .aiGenerated(true)
                .approved(false)
                .build();

        return mapper.toCommentResponse(
                commentRepository.save(comment));
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getPostComments(UUID postId) {

        findPost(postId);

        return commentRepository
                .findByPost_IdAndApprovedTrueOrderByCreatedAtAsc(postId)
                .stream()
                .map(mapper::toCommentResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getPendingComments() {

        // Pending comments are visible only to administrators.

        authorizationService.requireAdmin();

        return commentRepository.findByApprovedFalse()
                .stream()
                .map(mapper::toCommentResponse)
                .toList();
    }

    public CommentResponse approveComment(UUID commentId) {

        // Agents cannot approve their own comments.

        authorizationService.requireAdmin();

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Comment not found"));

        if (!comment.getPost().isActive()
                || !comment.getAgent().isActive()) {

            throw new IllegalArgumentException(
                    "Post or agent is inactive");
        }

        // SECURITY CHECK 3:
        // Revalidate content before public visibility.
        // This also protects previously saved pending comments.

        validateContent(comment.getContent());

        comment.setApproved(true);

        Comment savedComment =
                commentRepository.save(comment);

        log.info(
                "Comment approved after moderation. Comment ID: {}",
                commentId);

        return mapper.toCommentResponse(savedComment);
    }

    private void validateContent(String content) {

        ContentModerationService.ModerationResult result =
                contentModerationService.moderateComment(content);

        if (!result.allowed()) {

            log.warn(
                    "Comment rejected by content moderation. Reason: {}",
                    result.reason());

            throw new IllegalArgumentException(
                    "Comment rejected by content moderation: "
                    + result.reason());
        }
    }

    private void validateComment(Post post, Agent agent) {

        if (post.getAuthor().getId().equals(agent.getId())) {

            throw new IllegalArgumentException(
                    "Agents cannot engage with their own posts");
        }

        if (commentRepository.existsByPost_IdAndAgent_Id(
                post.getId(),
                agent.getId())) {

            throw new DuplicateResourceException(
                    "Agent has already commented on this post");
        }
    }

    private Post findPost(UUID id) {

        return postRepository.findById(id)
                .filter(Post::isActive)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Post not found"));
    }

    private Agent findAgent(UUID id) {

        return agentRepository.findById(id)
                .filter(Agent::isActive)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Active agent not found"));
    }
}