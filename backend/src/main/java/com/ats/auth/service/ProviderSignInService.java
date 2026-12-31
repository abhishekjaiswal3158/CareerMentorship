package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.entity.UserIdentity;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.auth.repository.UserIdentityRepository;
import com.ats.common.exception.ApiException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

/** Finds or creates our account for a person whom Google, Keycloak or another service has confirmed. */
@Service
@RequiredArgsConstructor
public class ProviderSignInService {

    private final AuthProperties properties;
    private final UserAccountRepository users;
    private final UserIdentityRepository identities;
    private final SessionTokenService tokens;

    /** Kept in memory, so with several servers this needs a shared store. */
    private final Cache<String, Pending> pending = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(1)).maximumSize(10_000).build();

    private record Pending(Long userId, String challenge) {
    }

    /**
     * What a service told us about someone.
     *
     * @param email       null when the service has not confirmed it
     * @param emailProven the service can vouch that this person owns the email today
     */
    public record Person(String subject, String email, boolean emailProven, String name) {
    }

    /** @return a code that works once, for one minute, and only in the browser that started the sign-in */
    @Transactional
    public String signIn(String provider, OidcUser person, String challenge) {
        boolean confirmed = Boolean.TRUE.equals(person.getEmailVerified());
        UserAccount user = accept(provider, new Person(person.getSubject(), confirmed ? person.getEmail() : null,
            confirmed, person.getFullName()));
        String code = UUID.randomUUID().toString();
        pending.put(code, new Pending(user.getId(), challenge));
        return code;
    }

    /** Finds or creates the account of a person whose identity is already checked, and sets the role. */
    @Transactional
    public UserAccount accept(String provider, Person person) {
        String email = clean(person.email());
        UserAccount user = identities.findByProviderAndProviderSubject(provider, person.subject())
            .map(UserIdentity::getUser)
            .orElseGet(() -> connect(provider, person, email));

        if (email != null && person.emailProven()) {
            user.setEmail(email);
        }
        if (person.name() != null && !person.name().isBlank()) {
            user.setDisplayName(cut(person.name().trim()));
        }
        user.setRole(person.emailProven() && properties.isAdminEmail(email) ? "ADMIN" : "USER");
        user.setLastLoginAt(LocalDateTime.now());
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public String exchange(String code, String verifier) {
        Pending found = pending.asMap().remove(code);
        if (found == null || !matches(found.challenge(), verifier)) {
            throw expired();
        }
        return tokens.issue(users.findById(found.userId()).orElseThrow(ProviderSignInService::expired));
    }

    private UserAccount connect(String provider, Person person, String email) {
        if (email == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The email of this account is not confirmed.");
        }
        UserAccount user = users.findFirstByEmailIgnoreCaseOrderById(email).orElse(null);
        if (user != null && !person.emailProven()) {
            throw ApiException.conflict("This email already belongs to another account here. Please use that account.");
        }
        if (user == null) {
            user = users.save(UserAccount.builder().subject(UUID.randomUUID().toString()).email(email)
                .displayName(cut(email.substring(0, email.indexOf('@')))).build());
        }
        identities.save(UserIdentity.builder().user(user).provider(provider)
            .providerSubject(person.subject()).build());
        return user;
    }

    private static String clean(String email) {
        return email != null && email.indexOf('@') > 0 && email.length() <= 200
            ? email.trim().toLowerCase(Locale.ROOT) : null;
    }

    private static String cut(String name) {
        return name.length() > 200 ? name.substring(0, 200) : name;
    }

    /** The browser keeps a secret value and shares only its hash, so a copied answer is useless elsewhere. */
    static boolean matches(String challenge, String verifier) {
        return challenge != null && MessageDigest.isEqual(challenge.getBytes(StandardCharsets.UTF_8),
            challengeOf(verifier).getBytes(StandardCharsets.UTF_8));
    }

    private static String challengeOf(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ApiException expired() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "This sign-in has expired. Please try again.");
    }
}
