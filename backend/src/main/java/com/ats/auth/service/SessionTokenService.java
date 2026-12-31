package com.ats.auth.service;

import com.ats.auth.AuthProperties;
import com.ats.auth.entity.UserAccount;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Makes our own session token. It is the same for every way of signing in and says only who the person is. */
@Service
@RequiredArgsConstructor
public class SessionTokenService {

    public static final String ISSUER = "https://techcounsel.local";

    private final AuthProperties properties;

    public String issue(UserAccount user) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .subject(user.getSubject())
            .claim("email", user.getEmail())
            .claim("name", user.getDisplayName())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(Duration.ofHours(properties.getSessionHours()))))
            .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(properties.getJwtSecret().getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create a sign-in token", ex);
        }
    }
}
