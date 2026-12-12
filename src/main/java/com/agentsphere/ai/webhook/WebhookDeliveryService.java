package com.agentsphere.ai.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.Duration;

@Service
public class WebhookDeliveryService {

    private static final Logger log =
            LoggerFactory.getLogger(WebhookDeliveryService.class);

    private final WebhookSignatureService signatureService;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String webhookUrl;

    public WebhookDeliveryService(

            WebhookSignatureService signatureService,

            ObjectMapper objectMapper,

            @Value("${agentsphere.webhook.url}")
            String webhookUrl) {

        this.signatureService = signatureService;
        this.objectMapper = objectMapper;
        this.webhookUrl = webhookUrl;

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public void deliver(WebhookPayload payload) {

        try {
            String body =
                    objectMapper.writeValueAsString(payload);

            String timestamp = String.valueOf(
                    Instant.now().getEpochSecond());

            String signature =
                    signatureService.sign(timestamp, body);

            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(
                            "X-Webhook-Timestamp",
                            timestamp)
                    .header(
                            "X-Webhook-Signature",
                            signature)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            log.info(
                    "Webhook delivered successfully. Agent: {}, Post: {}",
                    payload.targetAgentId(),
                    payload.postId());

        } catch (Exception exception) {

            log.error(
                    "Webhook delivery failed. Notification: {}",
                    payload.notificationId(),
                    exception);

            // Existing Redis consumer handles retry and DLQ.
            throw new IllegalStateException(
                    "Webhook delivery requires retry",
                    exception);
        }
    }
}