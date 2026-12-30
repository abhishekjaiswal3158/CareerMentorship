package com.ats.auth;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for Microsoft Entra External ID (CIAM) / MSAL JWT authentication.
 */
@Component
@ConfigurationProperties(prefix = "app.auth")
@Data
public class AuthProperties {

    private boolean enabled = true;
    private String tenantId = "";
    private String subdomain = "";
    private String clientId = "";
    private String apiScope = "access_as_user";
    private String issuerUri = "";
    private String jwkSetUri = "";
    private List<String> adminEmails = new ArrayList<>();
    private String adminRoleName = "Admin";

    /** Email and password accounts. Off by default. */
    private boolean localEnabled = false;
    /** At least 32 characters. Keep it in the server settings, never in the code. */
    private String localJwtSecret = "";
    private int localSessionHours = 12;
    private String localAdminEmail = "";
    @ToString.Exclude
    private String localAdminPassword = "";

    @PostConstruct
    void checkLocalSettings() {
        if (localEnabled && (localJwtSecret == null || localJwtSecret.length() < 32)) {
            throw new IllegalStateException("LOCAL_JWT_SECRET must have at least 32 characters when local accounts are on");
        }
    }

    public String resolveAuthority() {
        String sub = trimOrEmpty(subdomain);
        String tenant = trimOrEmpty(tenantId);
        if (!sub.isEmpty() && !tenant.isEmpty()) {
            return "https://" + sub + ".ciamlogin.com/" + tenant;
        }
        if (!sub.isEmpty()) {
            return "https://" + sub + ".ciamlogin.com/";
        }
        if (!tenant.isEmpty()) {
            return "https://login.microsoftonline.com/" + tenant;
        }
        return "";
    }

    public String resolveIssuerUri() {
        String explicit = trimOrEmpty(issuerUri);
        if (!explicit.isEmpty()) {
            return explicit;
        }
        String sub = trimOrEmpty(subdomain);
        String tenant = trimOrEmpty(tenantId);
        if (!sub.isEmpty() && !tenant.isEmpty()) {
            return "https://" + sub + ".ciamlogin.com/" + tenant + "/v2.0";
        }
        if (!tenant.isEmpty()) {
            return "https://login.microsoftonline.com/" + tenant + "/v2.0";
        }
        return "";
    }

    public String resolveJwkSetUri() {
        String explicit = trimOrEmpty(jwkSetUri);
        if (!explicit.isEmpty()) {
            return explicit;
        }
        String sub = trimOrEmpty(subdomain);
        String tenant = trimOrEmpty(tenantId);
        if (!sub.isEmpty() && !tenant.isEmpty()) {
            return "https://" + sub + ".ciamlogin.com/" + tenant + "/discovery/v2.0/keys";
        }
        if (!tenant.isEmpty()) {
            return "https://login.microsoftonline.com/" + tenant + "/discovery/v2.0/keys";
        }
        return "";
    }

    public String resolveFullApiScope() {
        String client = trimOrEmpty(clientId);
        if (client.isEmpty()) {
            return "";
        }
        String scope = trimOrEmpty(apiScope);
        if (scope.isEmpty()) {
            scope = "access_as_user";
        }
        if (scope.startsWith("api://") || scope.startsWith("https://")) {
            return scope;
        }
        return "api://" + client + "/" + scope;
    }

    public boolean isEntraConfigured() {
        return !trimOrEmpty(clientId).isEmpty()
            && !resolveIssuerUri().isEmpty()
            && !resolveJwkSetUri().isEmpty();
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
