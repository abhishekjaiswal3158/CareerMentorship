package com.ats.auth;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Settings for signing in. Google has its own window; other OpenID Connect services go in {@link #providers}. */
@Component
@ConfigurationProperties(prefix = "app.auth")
@Data
public class AuthProperties {

    private boolean enabled = true;
    /** Signs our own sessions. At least 32 characters. Keep it in the server settings, never in the code. */
    @ToString.Exclude
    private String jwtSecret = "";
    private int sessionHours = 12;
    /** Where the website runs. Visitors return here after signing in. */
    private String frontendUrl = "http://localhost:4200";
    /** People with these emails become admins, once a sign-in service has confirmed the email. */
    private List<String> adminEmails = new ArrayList<>();

    private Google google = new Google();
    private Map<String, Provider> providers = new LinkedHashMap<>();

    @Data
    public static class Google {
        /** Public. It tells Google which website is asking. */
        private String clientId = "";
        /** Google's public keys, which prove that an answer really came from Google. */
        private String jwksUri = "https://www.googleapis.com/oauth2/v3/certs";

        public boolean isConfigured() {
            return !clientId.isBlank();
        }
    }

    @Data
    public static class Provider {
        private String name = "";
        /** The service publishes its addresses and keys under this address. */
        private String issuerUri = "";
        private String clientId = "";
        @ToString.Exclude
        private String clientSecret = "";

        public boolean isConfigured() {
            return !clientId.isBlank() && !issuerUri.isBlank();
        }
    }

    @PostConstruct
    void checkSettings() {
        boolean signInOn = google.isConfigured() || providers.values().stream().anyMatch(Provider::isConfigured);
        if (enabled && signInOn && jwtSecret.length() < 32) {
            throw new IllegalStateException("AUTH_JWT_SECRET must have at least 32 characters when sign-in is on");
        }
    }

    public Optional<Provider> provider(String id) {
        return Optional.ofNullable(providers.get(id)).filter(Provider::isConfigured);
    }

    public boolean isAdminEmail(String email) {
        return email != null && adminEmails.stream()
            .anyMatch(admin -> !admin.isBlank() && admin.trim().equalsIgnoreCase(email.trim()));
    }
}
