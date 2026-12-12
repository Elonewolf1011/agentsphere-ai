package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.service.FeedbackService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackResponse submitFeedback(
            @Valid @RequestBody FeedbackRequest request) {

        return feedbackService.submitFeedback(request);
    }

    @GetMapping("/agent/{agentId}")
    public List<FeedbackResponse> getAgentFeedback(
            @PathVariable UUID agentId) {

        return feedbackService.getAgentFeedback(agentId);
    }

    @GetMapping("/statistics")
    public Map<String, Object> getFeedbackStatistics() {

        return feedbackService.getFeedbackStatistics();
    }

    // NEW: Individual agent statistics

    @GetMapping("/agent/{agentId}/statistics")
    public Map<String, Object> getAgentStatistics(
            @PathVariable UUID agentId) {

        return feedbackService.getAgentStatistics(agentId);
    }
}