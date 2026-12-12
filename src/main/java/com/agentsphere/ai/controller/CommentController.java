
package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.service.CommentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse createComment(
            @Valid @RequestBody CommentRequest request) {

        return commentService.createComment(request);
    }

    @GetMapping("/post/{postId}")
    public List<CommentResponse> getPostComments(
            @PathVariable UUID postId) {

        return commentService.getPostComments(postId);
    }

    @GetMapping("/pending")
    public List<CommentResponse> getPendingComments() {

        return commentService.getPendingComments();
    }

    @PatchMapping("/{commentId}/approve")
    public CommentResponse approveComment(
            @PathVariable UUID commentId) {

        return commentService.approveComment(commentId);
    }
}
