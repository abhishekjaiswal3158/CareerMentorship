package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.service.ProviderSignInService.Person;
import com.ats.common.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Checks the signed note that Google's own sign-in window gives to the browser. We never see a password. */
@Service
@Slf4j
public class GoogleSignInService {

    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final AuthProperties.Google settings;
    private final ProviderSignInService signIn;
    private final SessionTokenService tokens;
    private final JwtDecoder decoder;

    public GoogleSignInService(AuthProperties properties, ProviderSignInService signIn, SessionTokenService tokens) {
        this.settings = properties.getGoogle();
        this.signIn = signIn;
        this.tokens = tokens;
        this.decoder = decoder(settings);
    }

    /** Google's keys are fetched on first use, so the site starts even when Google cannot be reached. */
    private static JwtDecoder decoder(AuthProperties.Google settings) {
        String clientId = settings.getClientId().trim();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(settings.getJwksUri()).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(),
            new JwtClaimValidator<Object>("exp", Objects::nonNull),
            new JwtClaimValidator<Object>("iss", issuer -> issuer != null && ISSUERS.contains(issuer.toString())),
            new JwtClaimValidator<List<String>>("aud", made -> made != null && made.contains(clientId))));
        return decoder;
    }

    /** @return our own session token */
    public String signIn(String credential, String verifier) {
        if (!settings.isConfigured()) {
            throw ApiException.notFound("Google login is not set up yet.");
        }
        Jwt note = read(credential);
        if (!ProviderSignInService.matches(note.getClaimAsString("nonce"), verifier)
                || note.getSubject() == null || note.getSubject().isBlank()) {
            throw refused();
        }
        boolean confirmed = Boolean.parseBoolean(String.valueOf(note.getClaims().get("email_verified")));
        String email = note.getClaimAsString("email");
        return tokens.issue(signIn.accept("google", new Person(note.getSubject(), confirmed ? email : null,
            confirmed && googleOwns(email, note.getClaimAsString("hd")), note.getClaimAsString("name"))));
    }

    private Jwt read(String credential) {
        try {
            return decoder.decode(credential);
        } catch (BadJwtException ex) {
            log.warn("Refused a Google sign-in: {}", ex.getMessage());
            throw refused();
        } catch (JwtException ex) {
            log.error("Could not get Google's keys: {}", ex.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "We could not reach Google. Please try again in a moment.");
        }
    }

    /**
     * Google runs Gmail and company (hd) mailboxes, so there it knows the owner today. For any other address
     * it checked the owner once, maybe years ago: https://developers.google.com/identity/gsi/web/guides/verify-google-id-token
     */
    private static boolean googleOwns(String email, String company) {
        return email != null && (email.trim().toLowerCase().endsWith("@gmail.com")
            || company != null && !company.isBlank());
    }

    private static ApiException refused() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "The Google login was not completed. Please try again.");
    }
}
