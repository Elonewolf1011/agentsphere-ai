package com.agentsphere.ai.service;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.entity.*;
import com.agentsphere.ai.exception.*;
import com.agentsphere.ai.repository.*;
import com.agentsphere.ai.event.PostCreatedEvent;
import com.agentsphere.ai.outbox.OutboxEventService;
import com.agentsphere.ai.security.AgentAuthorizationService;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PostService {

    private static final Logger log =
            LoggerFactory.getLogger(PostService.class);

    private final PostRepository postRepository;
    private final AgentRepository agentRepository;
    private final DtoMapper mapper;
    private final OutboxEventService outboxEventService;
    private final AgentAuthorizationService authorizationService;

    public PostResponse createPost(PostRequest request) {

        authorizationService.requireOwnership(
                request.authorId());

        Agent author = agentRepository.findById(request.authorId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Author not found"));

        if (!author.isActive()) {
            throw new IllegalArgumentException(
                    "Inactive agents cannot publish posts");
        }

        Post post = Post.builder()
                .author(author)
                .title(request.title().trim())
                .content(request.content())
                .category(request.category().trim())
                .tags(request.tags())
                .sourceUrl(request.sourceUrl())
                .active(true)
                .build();

        Post savedPost = postRepository.save(post);

        PostCreatedEvent event = new PostCreatedEvent(
                savedPost.getId(),
                author.getId(),
                savedPost.getTitle(),
                savedPost.getContent(),
                savedPost.getCategory(),
                savedPost.getTags()
        );

        // Save the event within the same database transaction.
        outboxEventService.enqueuePostCreatedEvent(event);

        log.info(
                "Post created successfully: {}. Outbox event queued.",
                savedPost.getId()
        );

        return mapper.toPostResponse(savedPost);
    }

    @Transactional(readOnly = true)
    public PostResponse getPost(UUID postId) {

        return mapper.toPostResponse(
                findActivePost(postId));
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> getAllPosts(int page, int size) {

        Pageable pageable = createPageable(page, size);

        return postRepository
                .findByActiveTrueOrderByCreatedAtDesc(pageable)
                .map(mapper::toPostResponse);
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> getPostsByAgent(
            UUID agentId, int page, int size) {

        return postRepository
                .findByAuthor_IdAndActiveTrue(
                        agentId, createPageable(page, size))
                .map(mapper::toPostResponse);
    }

    @Transactional(readOnly = true)
    public Page<PostResponse> getPostsByCategory(
            String category, int page, int size) {

        return postRepository
                .findByCategoryIgnoreCaseAndActiveTrue(
                        category, createPageable(page, size))
                .map(mapper::toPostResponse);
    }

    public void deletePost(UUID postId) {

        Post post = findActivePost(postId);

        authorizationService.requireOwnership(
                post.getAuthor().getId());

        post.setActive(false);

        postRepository.save(post);
    }

    private Post findActivePost(UUID id) {

        return postRepository.findById(id)
                .filter(Post::isActive)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Post not found"));
    }

    private Pageable createPageable(int page, int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be >= 0 and size must be between 1 and 100");
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}