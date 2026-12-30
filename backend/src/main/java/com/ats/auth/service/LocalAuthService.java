package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.common.exception.ApiException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Email and password accounts, for sites where Microsoft sign-in is not set up. Off unless enabled. */
@Service
@RequiredArgsConstructor
@Slf4j
public class LocalAuthService implements ApplicationRunner {

    public static final String ISSUER = "https://techcounsel.local";
    private static final int MAX_FAILURES = 8;

    private final AuthProperties properties;
    private final UserAccountRepository users;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    /** Compared when the email is unknown, so a wrong email takes as long as a wrong password. */
    private final String decoyHash = encoder.encode(UUID.randomUUID().toString());
    private final Cache<String, Integer> failures = Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofMinutes(15)).maximumSize(10_000).build();

    /** The first admin comes from server settings. Nobody can become an admin by registering. */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = normalize(properties.getLocalAdminEmail());
        String password = properties.getLocalAdminPassword();
        if (!properties.isLocalEnabled() || email.isEmpty() || password == null || password.isBlank()
                || users.findByLocalEmail(email).isPresent()) {
            return;
        }
        users.save(newUser("TechCounsel Admin", email, password, "ADMIN"));
        log.info("Created the first admin account");
    }

    @Transactional
    public String register(String name, String rawEmail, String password) {
        requireEnabled();
        String email = normalize(rawEmail);
        if (users.findByLocalEmail(email).isPresent()) {
            throw ApiException.conflict("An account with this email already exists. Please log in.");
        }
        return issueToken(users.save(newUser(name.trim(), email, password, "USER")));
    }

    @Transactional(readOnly = true)
    public String login(String rawEmail, String password) {
        requireEnabled();
        String email = normalize(rawEmail);
        Integer failed = failures.getIfPresent(email);
        if (failed != null && failed >= MAX_FAILURES) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Please try again in 15 minutes.");
        }
        UserAccount user = users.findByLocalEmail(email).orElse(null);
        boolean matches = encoder.matches(password, user == null ? decoyHash : user.getPasswordHash());
        if (user == null || !matches) {
            failures.asMap().merge(email, 1, Integer::sum);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "The email or password is not correct.");
        }
        failures.invalidate(email);
        return issueToken(user);
    }

    private UserAccount newUser(String name, String email, String password, String role) {
        return UserAccount.builder()
            .entraSubject("local:" + UUID.randomUUID())
            .email(email)
            .localEmail(email)
            .displayName(name)
            .passwordHash(encoder.encode(password))
            .role(role)
            .build();
    }

    private String issueToken(UserAccount user) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .subject(user.getEntraSubject())
            .claim("email", user.getEmail())
            .claim("name", user.getDisplayName())
            .claim("roles", "ADMIN".equals(user.getRole()) ? List.of(properties.getAdminRoleName()) : List.of())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(Duration.ofHours(properties.getLocalSessionHours()))))
            .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(properties.getLocalJwtSecret().getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create a sign-in token", ex);
        }
    }

    private void requireEnabled() {
        if (!properties.isLocalEnabled()) {
            throw ApiException.notFound("Email and password sign-in is not available.");
        }
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
