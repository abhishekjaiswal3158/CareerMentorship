package com.ats.chatbot.whatsapp;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.whatsapp")
@Data
public class WhatsAppProperties {
    private boolean enabled = false;
    private String apiVersion = "v19.0";
    private String phoneNumberId = "";
    private String accessToken = "";
    private String appSecret = "";
    private String verifyToken = "";
}
