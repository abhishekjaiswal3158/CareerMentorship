package com.ats.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/** Stands in for Google in tests: it has its own key and signs the same kind of note. */
public final class TestGoogle {

    public static final String CLIENT_ID = "test-client.apps.googleusercontent.com";
    public static final String VERIFIER = "a-long-random-value-made-by-the-browser-123456";
    private static final RSAKey KEY = newKey();
    private static final HttpServer SERVER = startServer();

    private TestGoogle() {
    }

    public static String jwksUri() {
        return "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/certs";
    }

    /** The request body that the website sends after someone picks an account in Google's window. */
    public static Map<String, String> login(String subject, String email, String name) throws Exception {
        return Map.of("credential", note(subject, email, name, Map.of("hd", "example.com")), "verifier", VERIFIER);
    }

    /** @param changes claims to replace; an empty text removes the claim */
    public static String note(String subject, String email, String name, Map<String, Object> changes) throws Exception {
        return sign(KEY, subject, email, name, changes);
    }

    static String sign(RSAKey key, String subject, String email, String name, Map<String, Object> changes)
            throws Exception {
        Map<String, Object> claims = new HashMap<>(Map.of("iss", "https://accounts.google.com", "aud", CLIENT_ID,
            "sub", subject, "email", email, "email_verified", true, "name", name, "nonce", nonce(),
            "iat", new Date(), "exp", Date.from(Instant.now().plusSeconds(3600))));
        claims.putAll(changes);
        JWTClaimsSet.Builder set = new JWTClaimsSet.Builder();
        claims.forEach((claim, value) -> set.claim(claim, "".equals(value) ? null : value));
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("g1").build(), set.build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("g1").generate();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String nonce() throws Exception {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(VERIFIER.getBytes(StandardCharsets.UTF_8)));
    }

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] keys = new JWKSet(KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, keys.length);
                exchange.getResponseBody().write(keys);
                exchange.close();
            });
            server.start();
            return server;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
