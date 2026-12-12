package com.agentsphere.ai.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

@Service
public class WebhookSignatureService {

    private final String secret;

    public WebhookSignatureService(
            @Value("${agentsphere.webhook.secret}")
            String secret) {

        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException(
                    "Webhook secret must contain at least 32 characters");
        }

        this.secret = secret;
    }

    public String sign(String timestamp, String payload) {

        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                    secret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256");

            mac.init(key);

            byte[] signature = mac.doFinal(
                    (timestamp + "." + payload)
                            .getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(signature);

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Webhook signing failed", exception);
        }
    }

    public boolean verify(
            String timestamp,
            String payload,
            String signature) {

        if (timestamp == null || payload == null
                || signature == null
                || !signature.matches("[a-fA-F0-9]{64}")) {
            return false;
        }

        try {
            long sentAt = Long.parseLong(timestamp);
            long now = Instant.now().getEpochSecond();

            if (sentAt < now - 300 || sentAt > now + 30) {
                return false;
            }

            byte[] expected = HexFormat.of().parseHex(
                    sign(timestamp, payload));

            byte[] received = HexFormat.of()
                    .parseHex(signature);

            return MessageDigest.isEqual(expected, received);

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}