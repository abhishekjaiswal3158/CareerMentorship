package com.ats.chatbot.controller;

import com.ats.chatbot.dto.ChatMessageRequest;
import com.ats.chatbot.dto.ChatMessageResponse;
import com.ats.chatbot.service.ChatbotService;
import com.ats.programs.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;

    @PostMapping("/message")
    public ResponseEntity<ApiResponse<ChatMessageResponse>> sendMessage(@Valid @RequestBody ChatMessageRequest request) {
        ChatMessageResponse response = chatbotService.respondToMessage(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
