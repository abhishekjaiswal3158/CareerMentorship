package com.ats.chatbot.whatsapp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class WhatsAppService {

    private final WhatsAppProperties properties;
    private final RestClient restClient = RestClient.builder().build();

    public void sendText(String toE164, String text) {
        if (!properties.isEnabled()) {
            log.info("WhatsApp integration is disabled. Skipping outbound message to {}", toE164);
            return;
        }

        String phone = normalizePhone(toE164);
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Phone number is required for WhatsApp outbound message.");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("messaging_product", "whatsapp");
        body.put("to", phone);
        body.put("type", "text");
        body.put("text", Map.of("body", text));

        send(body);
    }

    public void sendTemplate(String toE164, String templateName, List<String> bodyParams) {
        if (!properties.isEnabled()) {
            log.info("WhatsApp integration is disabled. Skipping template to {}", toE164);
            return;
        }

        String phone = normalizePhone(toE164);
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Phone number is required for WhatsApp template message.");
        }

        List<Map<String, Object>> params = bodyParams.stream()
                .map(value -> {
                    Map<String, Object> param = new HashMap<>();
                    param.put("type", "text");
                    param.put("text", value);
                    return param;
                })
                .toList();

        Map<String, Object> body = new HashMap<>();
        body.put("messaging_product", "whatsapp");
        body.put("to", phone);
        body.put("type", "template");

        Map<String, Object> template = new HashMap<>();
        template.put("name", templateName);
        template.put("language", Map.of("code", "en"));

        Map<String, Object> component = new HashMap<>();
        component.put("type", "body");
        component.put("parameters", params);

        template.put("components", List.of(component));
        body.put("template", template);

        send(body);
    }

    private void send(Map<String, Object> payload) {
        String url = "https://graph.facebook.com/%s/%s/messages".formatted(properties.getApiVersion(), properties.getPhoneNumberId());

        restClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + properties.getAccessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String trimmed = phone.trim().replace(" ", "");
        if (trimmed.startsWith("+")) {
            return trimmed;
        }
        return "+" + trimmed;
    }
}
