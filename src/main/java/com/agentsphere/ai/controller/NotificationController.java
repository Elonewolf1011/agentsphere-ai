
package com.agentsphere.ai.controller;

import com.agentsphere.ai.dto.NotificationResponse;
import com.agentsphere.ai.service.NotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/agent/{agentId}")
    public Page<NotificationResponse> getAgentNotifications(
            @PathVariable UUID agentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return notificationService.getAgentNotifications(
                agentId, page, size);
    }

    @GetMapping("/post/{postId}")
    public List<NotificationResponse> getPostNotifications(
            @PathVariable UUID postId) {

        return notificationService.getPostNotifications(postId);
    }

    @GetMapping("/agent/{agentId}/unread-count")
    public Map<String, Long> getUnreadCount(
            @PathVariable UUID agentId) {

        return Map.of(
                "unreadCount",
                notificationService.getUnreadCount(agentId));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markAsRead(
            @PathVariable UUID notificationId) {

        return notificationService.markAsRead(notificationId);
    }
}
