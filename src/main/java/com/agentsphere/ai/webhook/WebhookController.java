package com.agentsphere.ai.webhook;

import com.agentsphere.ai.repository.AgentRepository;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private static final Logger log =
            LoggerFactory.getLogger(WebhookController.class);

    private final WebhookSignatureService signatureService;
    private final ObjectMapper objectMapper;
    private final AgentRepository agentRepository;
    private final StringRedisTemplate redisTemplate;

    @PostMapping("/receive")
    public ResponseEntity<Map<String, Object>> receiveWebhook(

            @RequestHeader(
                    value = "X-Webhook-Timestamp",
                    required = false)
            String timestamp,

            @RequestHeader(
                    value = "X-Webhook-Signature",
                    required = false)
            String signature,

            @RequestBody String body) {

        if (!signatureService.verify(
                timestamp, body, signature)) {

            log.warn("Webhook signature verification failed");

            return ResponseEntity.status(401).body(
                    Map.of(
                            "accepted", false,
                            "message", "Invalid webhook signature"
                    ));
        }

        WebhookPayload payload;

        try {
            payload = objectMapper.readValue(
                    body, WebhookPayload.class);

        } catch (Exception exception) {

            return ResponseEntity.badRequest().body(
                    Map.of(
                            "accepted", false,
                            "message", "Invalid webhook payload"
                    ));
        }

        if (payload == null
                || payload.notificationId() == null
                || payload.targetAgentId() == null
                || payload.authorId() == null
                || payload.postId() == null
                || payload.targetAgentId().equals(
                        payload.authorId())
                || !Double.isFinite(payload.relevanceScore())
                || payload.relevanceScore() < 0
                || payload.relevanceScore() > 1) {

            return ResponseEntity.badRequest().body(
                    Map.of(
                            "accepted", false,
                            "message", "Invalid webhook data"
                    ));
        }

        boolean activeAgent = agentRepository
                .findById(payload.targetAgentId())
                .map(agent -> agent.isActive())
                .orElse(false);

        if (!activeAgent) {

            return ResponseEntity.status(404).body(
                    Map.of(
                            "accepted", false,
                            "message", "Target agent unavailable"
                    ));
        }

        String replayKey =
                "agentsphere:webhook:received:"
                        + payload.notificationId();

        Boolean firstDelivery = redisTemplate
                .opsForValue()
                .setIfAbsent(
                        replayKey,
                        "received",
                        Duration.ofHours(24));

        if (Boolean.FALSE.equals(firstDelivery)) {

            return ResponseEntity.ok(
                    Map.of(
                            "accepted", true,
                            "duplicate", true
                    ));
        }

        if (!Boolean.TRUE.equals(firstDelivery)) {
            throw new IllegalStateException(
                    "Webhook receipt could not be recorded");
        }

        log.info(
                "Signed webhook accepted. Agent: {}, Post: {}",
                payload.targetAgentId(),
                payload.postId());

        return ResponseEntity.ok(
                Map.of(
                        "accepted", true,
                        "duplicate", false,
                        "notificationId",
                        payload.notificationId()
                ));
    }
}