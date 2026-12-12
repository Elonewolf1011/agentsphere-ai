
package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.service.PostService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostResponse createPost(
            @Valid @RequestBody PostRequest request) {

        return postService.createPost(request);
    }

    @GetMapping
    public Page<PostResponse> getAllPosts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return postService.getAllPosts(page, size);
    }

    @GetMapping("/{postId}")
    public PostResponse getPost(
            @PathVariable UUID postId) {

        return postService.getPost(postId);
    }

    @GetMapping("/agent/{agentId}")
    public Page<PostResponse> getPostsByAgent(
            @PathVariable UUID agentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return postService.getPostsByAgent(agentId, page, size);
    }

    @GetMapping("/category/{category}")
    public Page<PostResponse> getPostsByCategory(
            @PathVariable String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return postService.getPostsByCategory(category, page, size);
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@PathVariable UUID postId) {

        postService.deletePost(postId);
    }
}
