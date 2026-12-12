package com.ats.chatbot.whatsapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@RestController
@RequestMapping("/api/v1/whatsapp")
@RequiredArgsConstructor

public class WhatsAppWebhookController {

    private final WhatsAppWebhookProcessor processor;
    private final WhatsAppProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping("/webhook")
    public ResponseEntity<String> verifyWebhook(
            @RequestParam("hub.mode") String mode,
            @RequestParam("hub.verify_token") String token,
            @RequestParam("hub.challenge") String challenge) {

        if ("subscribe".equals(mode) && properties.getVerifyToken() != null && properties.getVerifyToken().equals(token)) {
            return ResponseEntity.ok(challenge);
        }

        return ResponseEntity.status(403).body("Verification failed");
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> receiveWebhook(
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody String payload) {

        if (!properties.isEnabled()) {
            return ResponseEntity.ok().build();
        }

        if (properties.getAppSecret() != null && !properties.getAppSecret().isBlank()) {
            String expected = "sha256=" + hmacSha256Hex(properties.getAppSecret(), payload);
            if (signature == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
                return ResponseEntity.status(401).build();
            }
        }

        processor.processIncomingMessage(payload);
        return ResponseEntity.ok().build();
    }

    private String hmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to verify WhatsApp signature", ex);
        }
    }
}
