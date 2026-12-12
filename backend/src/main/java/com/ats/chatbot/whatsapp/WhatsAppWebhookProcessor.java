package com.ats.chatbot.whatsapp;

import com.ats.chatbot.dto.ChatMessageRequest;
import com.ats.chatbot.dto.ChatMessageResponse;
import com.ats.chatbot.service.ChatbotService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class WhatsAppWebhookProcessor {

    private final ChatbotService chatbotService;
    private final WhatsAppService whatsAppService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Async
    public void processIncomingMessage(String rawPayload) {
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            JsonNode messageNode = root.path("entry").path(0)
                    .path("changes").path(0)
                    .path("value").path("messages").path(0);

            if (messageNode.isMissingNode()) {
                return;
            }

            String from = messageNode.path("from").asText(null);
            String text = messageNode.path("text").path("body").asText(null);
            if (from == null || text == null || text.isBlank()) {
                return;
            }

            String sessionId = "wa:" + from;
            ChatMessageRequest request = new ChatMessageRequest();
            request.setSessionId(sessionId);
            request.setMessage(text);

            ChatMessageResponse response = chatbotService.respondToMessage(request);
            if (response != null && response.getReply() != null && !response.getReply().isBlank()) {
                whatsAppService.sendText(from, response.getReply());
            }
        } catch (Exception ex) {
            log.error("Failed to process inbound WhatsApp message", ex);
        }
    }
}
