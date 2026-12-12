
package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.*;
import com.agentsphere.ai.service.SubscriptionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse subscribe(
            @Valid @RequestBody SubscriptionRequest request) {

        return subscriptionService.subscribe(request);
    }

    @GetMapping
    public List<SubscriptionResponse> getAllSubscriptions() {

        return subscriptionService.getAllSubscriptions();
    }

    @GetMapping("/agent/{agentId}")
    public List<SubscriptionResponse> getAgentSubscriptions(
            @PathVariable UUID agentId) {

        return subscriptionService.getAgentSubscriptions(agentId);
    }

    @DeleteMapping("/{subscriptionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(
            @PathVariable UUID subscriptionId) {

        subscriptionService.unsubscribe(subscriptionId);
    }
}
