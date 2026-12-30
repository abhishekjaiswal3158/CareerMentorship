package com.ats.config;

import com.ats.auth.AuthProperties;
import com.ats.auth.service.AuthService;
import com.ats.auth.service.LocalAuthService;
import com.ats.programs.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.nimbusds.jwt.JWTParser;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.*;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final AuthProperties authProperties;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Authentication required. Please sign in with your TechCounsel account."))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Access denied. Admin privileges are required for this action."))
            );

        if (!authProperties.isEnabled()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        } else {
            http
                .authorizeHttpRequests(auth -> auth
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/programs", "/api/v1/programs/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/resume-assessments/ai-status").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/resume-assessments/*").permitAll()
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/resume-assessments/*").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/resume-assessments").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/chatbot/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/chat/lead", "/api/v1/leads", "/api/v1/counselling-requests", "/api/v1/privacy/requests").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/mentors", "/api/v1/premium-services").permitAll()
                    // Called by the payment provider. The signature is checked in PaymentService
                    .requestMatchers(HttpMethod.POST, "/api/v1/payments/webhook").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                    .requestMatchers("/api/v1/whatsapp/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/auth/config").permitAll()
                    .requestMatchers("/h2-console/**").permitAll()
                    .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                    .requestMatchers("/api/v1/auth/**").authenticated()
                    .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt
                        .decoder(jwtDecoder)
                        .jwtAuthenticationConverter(jwtAuthenticationConverter())
                    )
                );
        }

        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
            if (authService.isAdminJwt(jwt)) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
            }
            return authorities;
        });
        return converter;
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    public JwtDecoder jwtDecoder() {
        JwtDecoder entra = entraDecoder();
        if (!authProperties.isLocalEnabled()) {
            return entra;
        }
        SecretKeySpec key = new SecretKeySpec(
            authProperties.getLocalJwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder local = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        local.setJwtValidator(JwtValidators.createDefaultWithIssuer(LocalAuthService.ISSUER));
        return token -> {
            // Each decoder accepts only its own algorithm, so one kind of token can never pass as the other
            String algorithm;
            try {
                algorithm = JWTParser.parse(token).getHeader().getAlgorithm().getName();
            } catch (ParseException ex) {
                throw new BadJwtException("Malformed token");
            }
            return "HS256".equals(algorithm) ? local.decode(token) : entra.decode(token);
        };
    }

    private JwtDecoder entraDecoder() {
        if (!authProperties.isEntraConfigured()) {
            return token -> {
                throw new BadJwtException(
                    "Microsoft Entra External ID is not configured on backend. Set ENTRA_TENANT_ID, ENTRA_CIAM_SUBDOMAIN, and ENTRA_CLIENT_ID.");
            };
        }

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(authProperties.resolveJwkSetUri()).build();
        decoder.setJwtValidator(buildTokenValidator());
        return decoder;
    }

    public OAuth2TokenValidator<Jwt> buildTokenValidator() {
        Set<String> acceptedIssuers = new LinkedHashSet<>();
        String primaryIssuer = authProperties.resolveIssuerUri();
        if (!primaryIssuer.isBlank()) {
            acceptedIssuers.add(primaryIssuer);
        }
        // Entra External ID CIAM v2.0 tokens may set iss with either <subdomain>.ciamlogin.com or <tenantId>.ciamlogin.com
        String tenantId = authProperties.getTenantId() != null ? authProperties.getTenantId().trim() : "";
        String subdomain = authProperties.getSubdomain() != null ? authProperties.getSubdomain().trim() : "";
        if (!subdomain.isBlank() && !tenantId.isBlank()) {
            acceptedIssuers.add("https://" + tenantId + ".ciamlogin.com/" + tenantId + "/v2.0");
            acceptedIssuers.add("https://" + subdomain + ".ciamlogin.com/" + tenantId + "/v2.0");
        }

        OAuth2TokenValidator<Jwt> issuerValidator = jwt -> {
            String iss = jwt.getIssuer() != null ? jwt.getIssuer().toString() : "";
            if (acceptedIssuers.contains(iss) || isAllowedMultiTenantEntraIssuer(tenantId, subdomain, iss, jwt)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                OAuth2ErrorCodes.INVALID_TOKEN,
                "Untrusted token issuer: " + iss,
                null
            ));
        };

        String clientId = authProperties.getClientId() != null ? authProperties.getClientId().trim() : "";
        Set<String> acceptedAudiences = Set.of(clientId, "api://" + clientId);

        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            List<String> audiences = jwt.getAudience();
            if (audiences != null && audiences.stream().anyMatch(acceptedAudiences::contains)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(
                OAuth2ErrorCodes.INVALID_TOKEN,
                "Token audience does not match configured Entra client ID.",
                null
            ));
        };

        return new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefault(),
            issuerValidator,
            audienceValidator
        );
    }

    private boolean isAllowedMultiTenantEntraIssuer(String tenantId, String subdomain, String iss, Jwt jwt) {
        if (!subdomain.isBlank() || tenantId.isBlank()) {
            return false;
        }
        String tid = jwt.getClaimAsString("tid");
        if (tid == null || tid.isBlank()) {
            return false;
        }
        String expectedTenantIss = "https://login.microsoftonline.com/" + tid.trim() + "/v2.0";
        if (!expectedTenantIss.equals(iss)) {
            return false;
        }
        String consumerTenantId = "9188040d-6c67-4c5b-b112-36a304b66dad";
        return switch (tenantId.toLowerCase(Locale.ROOT)) {
            case "common" -> true;
            case "consumers" -> consumerTenantId.equals(tid.trim());
            case "organizations" -> !consumerTenantId.equals(tid.trim());
            default -> false;
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200", "http://127.0.0.1:4200"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(message));
    }
}
